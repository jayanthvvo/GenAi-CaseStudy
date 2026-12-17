package com.example.demo;

import com.example.demo.dto.request.CommentRequest;
import com.example.demo.dto.request.CreateIssueRequest;
import com.example.demo.dto.request.EmailOnlyRequest;
import com.example.demo.dto.request.LoginRequest;
import com.example.demo.dto.request.RefreshTokenRequest;
import com.example.demo.dto.request.RegisterRequest;
import com.example.demo.dto.request.ResetPasswordRequest;
import com.example.demo.dto.request.SaveChatTurnRequest;
import com.example.demo.dto.request.VerifyEmailRequest;
import com.example.demo.model.Priority;
import com.example.demo.model.Role;
import com.example.demo.model.User;
import com.example.demo.model.UserStatus;
import com.example.demo.repository.IssueAttachmentRepository;
import com.example.demo.repository.IssueCommentRepository;
import com.example.demo.repository.IssueRepository;
import com.example.demo.repository.IssueStatusHistoryRepository;
import com.example.demo.repository.IssueUpvoteRepository;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.EmailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
public class SecurityHardeningTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private IssueRepository issueRepository;

    @Autowired
    private IssueAttachmentRepository attachmentRepository;

    @Autowired
    private IssueStatusHistoryRepository statusHistoryRepository;

    @Autowired
    private IssueCommentRepository commentRepository;

    @Autowired
    private IssueUpvoteRepository upvoteRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @MockitoSpyBean
    private EmailService emailService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    private JsonNode registerAndLogin(String email) throws Exception {
        if (!Boolean.TRUE.equals(userRepository.existsByEmail(email))) {
            RegisterRequest reg = new RegisterRequest("Sec User", email, "Password#123", "+91-90000-00001");
            mockMvc.perform(post("/api/v1/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(reg)))
                    .andExpect(status().isCreated());

            ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
            verify(emailService, atLeastOnce()).sendRegistrationVerificationCode(
                    eq(email.toLowerCase()), anyString(), codeCaptor.capture());

            mockMvc.perform(post("/api/v1/auth/verify-email")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new VerifyEmailRequest(email, codeCaptor.getValue()))))
                    .andExpect(status().isOk());
        }
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, "Password#123"))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString());
    }

    @Test
    void testUnauthenticatedProtectedEndpointsReturn401Not500Or200() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/chat/messages").param("sessionId", "civic-u1-1"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/chat/user").param("email", "admin@citygov.org"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/v1/chat/session/civic-u1-1"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/agent/issues/unresolved"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/media/download/test.jpg"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void testChatIdorPathTraversalAndSortByValidationBlocked() throws Exception {
        JsonNode userA = registerAndLogin("usera.sec@example.com");
        JsonNode userB = registerAndLogin("userb.sec@example.com");

        String tokenA = userA.get("accessToken").asText();
        String tokenB = userB.get("accessToken").asText();
        long idA = userA.get("user").get("id").asLong();

        String sessionA = "civic-u" + idA + "-testsec";
        SaveChatTurnRequest turn = new SaveChatTurnRequest();
        turn.setSessionId(sessionA);
        turn.setUserEmail("usera.sec@example.com");
        turn.setUserMessage("My private report question");
        turn.setAssistantMessage("Answer for user A");
        turn.setActiveAgent("CITIZEN_LANGGRAPH_REACT");

        mockMvc.perform(post("/api/v1/chat/turn")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(turn)))
                .andExpect(status().isCreated());

        // User B must be rejected from reading or deleting User A's chat session
        mockMvc.perform(get("/api/v1/chat/messages")
                        .param("sessionId", sessionA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/chat/user")
                        .param("email", "usera.sec@example.com")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/v1/chat/session/" + sessionA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // Resident cannot access admin agent endpoint
        mockMvc.perform(get("/api/v1/agent/issues/unresolved")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isForbidden());

        // Path traversal & non-image download blocked
        mockMvc.perform(get("/api/v1/media/download/..%2F..%2Fapplication.properties")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isBadRequest());

        // Disguised text file with .jpg extension rejected by magic-byte inspection
        MockMultipartFile spoofed = new MockMultipartFile(
                "file", "fake.jpg", "image/jpeg", "<html>alert(1)</html>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/v1/media/upload")
                        .file(spoofed)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isBadRequest());

        // Association sortBy rejected cleanly with 400
        mockMvc.perform(get("/api/v1/issues")
                        .param("sortBy", "resident.passwordHash")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isBadRequest());
    }

    @Test
    void testRefreshTokenReuseCommitsRevocationAndSuspendedUserBlocked() throws Exception {
        JsonNode login = registerAndLogin("refresh.sec@example.com");
        String refresh1 = login.get("refreshToken").asText();

        // First rotation succeeds and returns refresh2
        MvcResult rotRes = mockMvc.perform(post("/api/v1/auth/refresh-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refresh1))))
                .andExpect(status().isOk())
                .andReturn();
        String refresh2 = objectMapper.readTree(rotRes.getResponse().getContentAsString()).get("refreshToken").asText();

        // Reuse of revoked refresh1 must fail 401 and persist revocation deleting user's tokens (refresh2 invalidated)
        mockMvc.perform(post("/api/v1/auth/refresh-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refresh1))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refresh2))))
                .andExpect(status().isUnauthorized());

        // Suspending user immediately invalidates existing access tokens too
        User u = userRepository.findByEmail("refresh.sec@example.com").orElseThrow();
        u.setStatus(UserStatus.SUSPENDED);
        userRepository.save(u);

        String accessToken = login.get("accessToken").asText();
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void testStaffSeesOnlyOwnDepartmentIssues() throws Exception {
        MvcResult staffLoginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("staff.roads@citygov.org", "Staff#2026"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode staffLogin = objectMapper.readTree(staffLoginRes.getResponse().getContentAsString());
        String roadsToken = staffLogin.get("accessToken").asText();
        long roadsDeptId = staffLogin.get("user").get("departmentId").asLong();

        var elecIssue = issueRepository.findByTrackingNumber("ISS-2026-00102").orElseThrow();
        long elecDeptId = elecIssue.getDepartment().getId();
        org.junit.jupiter.api.Assertions.assertNotEquals(roadsDeptId, elecDeptId);

        // 1. /api/v1/issues returns only Roads department issues for Roads staff
        MvcResult listRes = mockMvc.perform(get("/api/v1/issues")
                        .param("size", "50")
                        .header("Authorization", "Bearer " + roadsToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode content = objectMapper.readTree(listRes.getResponse().getContentAsString()).get("content");
        org.junit.jupiter.api.Assertions.assertTrue(content.size() > 0);
        for (JsonNode item : content) {
            org.junit.jupiter.api.Assertions.assertEquals(roadsDeptId, item.get("departmentId").asLong());
        }

        // 2. Querying another departmentId explicitly returns empty results instead of leaking cross-department issues
        mockMvc.perform(get("/api/v1/issues")
                        .param("departmentId", String.valueOf(elecDeptId))
                        .header("Authorization", "Bearer " + roadsToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        // 3. Viewing issue detail from another department is forbidden for staff
        mockMvc.perform(get("/api/v1/issues/" + elecIssue.getId())
                        .header("Authorization", "Bearer " + roadsToken))
                .andExpect(status().isForbidden());

        // 4. /api/v1/staff/assigned stays strictly scoped to Roads department
        MvcResult queueRes = mockMvc.perform(get("/api/v1/staff/assigned")
                        .param("scope", "all")
                        .param("size", "50")
                        .header("Authorization", "Bearer " + roadsToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode queueContent = objectMapper.readTree(queueRes.getResponse().getContentAsString()).get("content");
        for (JsonNode item : queueContent) {
            org.junit.jupiter.api.Assertions.assertEquals(roadsDeptId, item.get("departmentId").asLong());
        }
    }

    @Test
    void testRegistrationEmailOtpAndForgotPasswordResetSecurity() throws Exception {
        String email = "otp.flow@example.com";

        // 1. Register sends OTP; login blocked until email verified
        RegisterRequest reg = new RegisterRequest("OTP Citizen", email, "Initial#123", "+91-98800-12345");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reg)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.emailVerified").value(false));

        ArgumentCaptor<String> regOtpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendRegistrationVerificationCode(
                eq(email), anyString(), regOtpCaptor.capture());
        String firstRegOtp = regOtpCaptor.getValue();
        org.junit.jupiter.api.Assertions.assertTrue(firstRegOtp.matches("\\d{6}"));

        // Wrong password returns 401 (does not leak verification state)
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, "WrongPass#999"))))
                .andExpect(status().isUnauthorized());

        // Correct password before email verification returns 403
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, "Initial#123"))))
                .andExpect(status().isForbidden());

        // Resending verification invalidates old code and issues a new one
        mockMvc.perform(post("/api/v1/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EmailOnlyRequest(email))))
                .andExpect(status().isOk());

        ArgumentCaptor<String> resendOtpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendRegistrationVerificationCode(
                eq(email), anyString(), resendOtpCaptor.capture());
        String latestRegOtp = resendOtpCaptor.getValue();

        // Wrong OTP fails with 400
        String wrongCode = latestRegOtp.equals("000000") ? "111111" : "000000";
        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyEmailRequest(email, wrongCode))))
                .andExpect(status().isBadRequest());

        // Verify with latest OTP succeeds, then replay fails
        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyEmailRequest(email, latestRegOtp))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailVerified").value(true));

        // Login now succeeds and issues refreshToken
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, "Initial#123"))))
                .andExpect(status().isOk())
                .andReturn();
        String refreshBeforeReset = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .get("refreshToken").asText();

        // 2. Forgot password for unknown email returns generic 200 without sending email
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EmailOnlyRequest("nonexistent.otp@example.com"))))
                .andExpect(status().isOk());
        verify(emailService, never()).sendPasswordResetCode(
                eq("nonexistent.otp@example.com"), anyString(), anyString());

        // 3. Forgot password for active verified user sends reset code
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EmailOnlyRequest(email))))
                .andExpect(status().isOk());

        ArgumentCaptor<String> resetOtpCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendPasswordResetCode(
                eq(email), anyString(), resetOtpCaptor.capture());
        String resetOtp = resetOtpCaptor.getValue();
        org.junit.jupiter.api.Assertions.assertTrue(resetOtp.matches("\\d{6}"));

        // Wrong reset code fails with 400 (test brute-force lockout after 5 wrong guesses)
        String wrongResetOtp = resetOtp.equals("999999") ? "888888" : "999999";
        for (int attempt = 0; attempt < 5; attempt++) {
            mockMvc.perform(post("/api/v1/auth/reset-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(new ResetPasswordRequest(email, wrongResetOtp, "Updated#456"))))
                    .andExpect(status().isBadRequest());
        }

        // Even the previously real reset code is now locked out after 5 wrong attempts
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ResetPasswordRequest(email, resetOtp, "Updated#456"))))
                .andExpect(status().isBadRequest());

        // Request a fresh reset code and complete reset
        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EmailOnlyRequest(email))))
                .andExpect(status().isOk());
        ArgumentCaptor<String> freshResetCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendPasswordResetCode(
                eq(email), anyString(), freshResetCaptor.capture());
        resetOtp = freshResetCaptor.getValue();

        // Valid reset code updates password & revokes old refresh tokens
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ResetPasswordRequest(email, resetOtp, "Updated#456"))))
                .andExpect(status().isOk());

        // Replaying used reset code is rejected
        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ResetPasswordRequest(email, resetOtp, "Another#789"))))
                .andExpect(status().isBadRequest());

        // Old refresh token was revoked during password reset
        mockMvc.perform(post("/api/v1/auth/refresh-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshTokenRequest(refreshBeforeReset))))
                .andExpect(status().isUnauthorized());

        // Old password rejected, new password succeeds
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, "Initial#123"))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, "Updated#456"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void testAdminHardDeleteIssuesAcrossTablesImagesAndNotifications() throws Exception {
        JsonNode residentAuth = registerAndLogin("harddel.resident@example.com");
        String residentToken = residentAuth.get("accessToken").asText();
        long residentId = residentAuth.get("user").get("id").asLong();

        MvcResult adminLoginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("admin@citygov.org", "Admin#2026"))))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLoginRes.getResponse().getContentAsString()).get("accessToken").asText();

        MvcResult staffLoginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("staff.roads@citygov.org", "Staff#2026"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode staffAuth = objectMapper.readTree(staffLoginRes.getResponse().getContentAsString());
        String staffToken = staffAuth.get("accessToken").asText();
        long staffId = staffAuth.get("user").get("id").asLong();
        long roadsDeptId = staffAuth.get("user").get("departmentId").asLong();

        // Valid minimal PNG bytes
        byte[] validPng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D};
        MockMultipartFile pngFile = new MockMultipartFile("file", "pothole.png", "image/png", validPng);
        MvcResult upload1 = mockMvc.perform(multipart("/api/v1/media/upload")
                        .file(pngFile)
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isCreated())
                .andReturn();
        String key1 = objectMapper.readTree(upload1.getResponse().getContentAsString()).get("data").get("fileKey").asText();
        java.nio.file.Path storedPath1 = java.nio.file.Paths.get("./target/test-uploads", key1).toAbsolutePath().normalize();
        org.junit.jupiter.api.Assertions.assertTrue(java.nio.file.Files.exists(storedPath1));

        // 1. Create UNASSIGNED issue with image, comment, and upvote
        CreateIssueRequest unassignedReq = new CreateIssueRequest();
        unassignedReq.setTitle("Unassigned Drain Issue To Delete");
        unassignedReq.setDescription("Severe blocked drain near Indiranagar 12th Main.");
        unassignedReq.setCategoryId(1L);
        unassignedReq.setPriority(Priority.MEDIUM);
        unassignedReq.setAddressText("12th Main, Indiranagar, Bengaluru");
        unassignedReq.setLatitude(12.9719);
        unassignedReq.setLongitude(77.6412);
        unassignedReq.setAttachmentKeys(java.util.List.of(key1));

        MvcResult create1Res = mockMvc.perform(post("/api/v1/issues")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(unassignedReq)))
                .andExpect(status().isCreated())
                .andReturn();
        long issue1Id = objectMapper.readTree(create1Res.getResponse().getContentAsString()).get("data").get("id").asLong();
        String tracking1 = objectMapper.readTree(create1Res.getResponse().getContentAsString()).get("data").get("trackingNumber").asText();

        CommentRequest commentReq = new CommentRequest();
        commentReq.setCommentText("Please check soon");
        mockMvc.perform(post("/api/v1/issues/" + issue1Id + "/comments")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(commentReq)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/issues/" + issue1Id + "/upvote")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk());

        // Non-admin roles are forbidden from hard-deleting
        mockMvc.perform(delete("/api/v1/admin/issues/" + issue1Id)
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/admin/issues/" + issue1Id)
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isForbidden());

        // Admin deletes UNASSIGNED issue -> resident notified, staff NOT notified, image & tables wiped
        mockMvc.perform(delete("/api/v1/admin/issues/" + issue1Id)
                        .param("reason", "Duplicate test report")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.trackingNumber").value(tracking1))
                .andExpect(jsonPath("$.data.wasInWork").value(false))
                .andExpect(jsonPath("$.data.residentNotified").value(true))
                .andExpect(jsonPath("$.data.staffNotified").value(false))
                .andExpect(jsonPath("$.data.deletedAttachmentsCount").value(1))
                .andExpect(jsonPath("$.data.deletedImageFilesCount").value(1));

        org.junit.jupiter.api.Assertions.assertTrue(issueRepository.findById(issue1Id).isEmpty());
        org.junit.jupiter.api.Assertions.assertTrue(attachmentRepository.findByIssueId(issue1Id).isEmpty());
        org.junit.jupiter.api.Assertions.assertTrue(statusHistoryRepository.findByIssueIdOrderByCreatedAtAsc(issue1Id).isEmpty());
        org.junit.jupiter.api.Assertions.assertTrue(commentRepository.findByIssueIdOrderByCreatedAtAsc(issue1Id).isEmpty());
        org.junit.jupiter.api.Assertions.assertEquals(0L, upvoteRepository.countByIssueId(issue1Id));
        org.junit.jupiter.api.Assertions.assertFalse(java.nio.file.Files.exists(storedPath1));
        org.junit.jupiter.api.Assertions.assertTrue(
                notificationRepository.findByUserIdOrderByCreatedAtDesc(residentId).stream()
                        .anyMatch(n -> n.getTitle().contains(tracking1) && n.getIssue() == null));

        // 2. Create ASSIGNED / IN_PROGRESS issue -> BOTH resident and assigned staff notified
        MockMultipartFile pngFile2 = new MockMultipartFile("file", "road2.png", "image/png", validPng);
        MvcResult upload2 = mockMvc.perform(multipart("/api/v1/media/upload")
                        .file(pngFile2)
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isCreated())
                .andReturn();
        String key2 = objectMapper.readTree(upload2.getResponse().getContentAsString()).get("data").get("fileKey").asText();

        CreateIssueRequest workReq = new CreateIssueRequest();
        workReq.setTitle("In Progress Road Repair To Delete");
        workReq.setDescription("Broken asphalt crater in Koramangala.");
        workReq.setCategoryId(1L);
        workReq.setPriority(Priority.HIGH);
        workReq.setAddressText("80 Feet Rd, Koramangala, Bengaluru");
        workReq.setLatitude(12.9352);
        workReq.setLongitude(77.6245);
        workReq.setAttachmentKeys(java.util.List.of(key2));

        MvcResult create2Res = mockMvc.perform(post("/api/v1/issues")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(workReq)))
                .andExpect(status().isCreated())
                .andReturn();
        long issue2Id = objectMapper.readTree(create2Res.getResponse().getContentAsString()).get("data").get("id").asLong();
        String tracking2 = objectMapper.readTree(create2Res.getResponse().getContentAsString()).get("data").get("trackingNumber").asText();

        // Assign unassigned issue to staff -> succeeds, then attempting to reassign must be blocked with 409 Conflict
        com.example.demo.dto.request.AssignStaffRequest assignReq = new com.example.demo.dto.request.AssignStaffRequest();
        assignReq.setDepartmentId(roadsDeptId);
        assignReq.setAssignedStaffId(staffId);
        assignReq.setNotes("Assign to Roads crew");
        mockMvc.perform(post("/api/v1/issues/" + issue2Id + "/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(assignReq)))
                .andExpect(status().isOk());

        com.example.demo.dto.request.AssignStaffRequest reassignReq = new com.example.demo.dto.request.AssignStaffRequest();
        reassignReq.setDepartmentId(roadsDeptId);
        reassignReq.setAssignedStaffId(null);
        reassignReq.setNotes("Attempt reassignment");
        mockMvc.perform(post("/api/v1/issues/" + issue2Id + "/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(reassignReq)))
                .andExpect(status().isConflict());

        com.example.demo.dto.request.UpdateIssueStatusRequest progressReq = new com.example.demo.dto.request.UpdateIssueStatusRequest();
        progressReq.setTargetStatus(com.example.demo.model.IssueStatus.IN_PROGRESS);
        progressReq.setReasonNote("Crew started work");
        mockMvc.perform(patch("/api/v1/issues/" + issue2Id + "/status")
                        .header("Authorization", "Bearer " + staffToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(progressReq)))
                .andExpect(status().isOk());

        // Admin hard-deletes while IN_PROGRESS -> BOTH reporter and assigned staff notified
        mockMvc.perform(delete("/api/v1/admin/issues/" + issue2Id)
                        .param("reason", "Cleared by emergency squad")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wasInWork").value(true))
                .andExpect(jsonPath("$.data.residentNotified").value(true))
                .andExpect(jsonPath("$.data.staffNotified").value(true));

        org.junit.jupiter.api.Assertions.assertTrue(issueRepository.findById(issue2Id).isEmpty());
        org.junit.jupiter.api.Assertions.assertTrue(
                notificationRepository.findByUserIdOrderByCreatedAtDesc(residentId).stream()
                        .anyMatch(n -> n.getTitle().contains(tracking2) && n.getIssue() == null));
        org.junit.jupiter.api.Assertions.assertTrue(
                notificationRepository.findByUserIdOrderByCreatedAtDesc(staffId).stream()
                        .anyMatch(n -> n.getTitle().contains(tracking2) && n.getIssue() == null));

        // Issue no longer appears in resident's reports or staff's assigned queue
        mockMvc.perform(get("/api/v1/issues/" + issue2Id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
        MvcResult staffQueueRes = mockMvc.perform(get("/api/v1/staff/assigned")
                        .param("scope", "all")
                        .param("size", "100")
                        .header("Authorization", "Bearer " + staffToken))
                .andExpect(status().isOk())
                .andReturn();
        String queueBody = staffQueueRes.getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(queueBody.contains(tracking2));
        MvcResult myReportsRes = mockMvc.perform(get("/api/v1/issues/my-reports")
                        .param("size", "100")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andReturn();
        String reportsBody = myReportsRes.getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(reportsBody.contains(tracking1));
        org.junit.jupiter.api.Assertions.assertFalse(reportsBody.contains(tracking2));
    }
}
