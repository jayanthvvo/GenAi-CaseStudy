package com.example.demo;

import com.example.demo.dto.request.CreateIssueRequest;
import com.example.demo.dto.request.LoginRequest;
import com.example.demo.dto.request.RegisterRequest;
import com.example.demo.dto.request.VerifyEmailRequest;
import com.example.demo.model.Priority;
import com.example.demo.service.EmailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
public class AuthAndIssueIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @MockitoSpyBean
    private EmailService emailService;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    void testEndToEndResidentFlow() throws Exception {
        // 1. Register new resident (sends 6-digit email verification code)
        RegisterRequest registerReq = new RegisterRequest(
                "Integration Resident",
                "resident.integration@example.com",
                "Password#123",
                "+1-555-098-7654"
        );

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("resident.integration@example.com"))
                .andExpect(jsonPath("$.data.emailVerified").value(false));

        // Login must be blocked until email is verified
        LoginRequest loginReq = new LoginRequest("resident.integration@example.com", "Password#123");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isForbidden());

        // Capture verification code dispatched via EmailService and verify email
        ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendRegistrationVerificationCode(
                eq("resident.integration@example.com"), anyString(), codeCaptor.capture());

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyEmailRequest(
                                "resident.integration@example.com", codeCaptor.getValue()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emailVerified").value(true));

        // 2. Login to get JWT after verification
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        JsonNode jsonNode = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String token = jsonNode.get("accessToken").asText();

        // 3. Check duplicate / nearby before submission
        mockMvc.perform(get("/api/v1/issues/nearby")
                        .param("latitude", "12.9716")
                        .param("longitude", "77.5946")
                        .param("categoryId", "1")
                        .param("radiusMeters", "500")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        // 4. Submit a new Issue
        CreateIssueRequest createReq = new CreateIssueRequest();
        createReq.setTitle("Sunken sewer manhole cover");
        createReq.setDescription("Manhole cover is sunken 4 inches below road grade.");
        createReq.setCategoryId(1L);
        createReq.setPriority(Priority.HIGH);
        createReq.setAddressText("MG Road, Bengaluru");
        createReq.setLatitude(12.9756);
        createReq.setLongitude(77.6066);

        MvcResult createResult = mockMvc.perform(post("/api/v1/issues")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.trackingNumber").isNotEmpty())
                .andExpect(jsonPath("$.data.status").value("REPORTED"))
                .andReturn();

        JsonNode issueNode = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long issueId = issueNode.get("data").get("id").asLong();

        // 5. Upvote the issue
        mockMvc.perform(post("/api/v1/issues/" + issueId + "/upvote")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasUserUpvoted").value(true))
                .andExpect(jsonPath("$.data.upvoteCount").value(1));

        // 6. Get Issue Details
        mockMvc.perform(get("/api/v1/issues/" + issueId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Sunken sewer manhole cover"))
                .andExpect(jsonPath("$.data.upvoteCount").value(1))
                .andExpect(jsonPath("$.data.hasUserUpvoted").value(true));
    }

    @Test
    void testCategoriesAndDepartmentsAccessForResidentsAndPublic() throws Exception {
        // 1. Verify categories endpoint accessible to public / normal users without 403 Forbidden
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());

        // 2. Verify departments endpoint accessible to public / normal users without 403 Forbidden
        mockMvc.perform(get("/api/v1/departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").isArray());
    }
}
