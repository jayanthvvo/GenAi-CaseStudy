package com.cityreporter.ai;

import com.cityreporter.ai.client.CityReporterBackendClient;
import com.cityreporter.ai.client.CityReporterMcpClient;
import com.cityreporter.ai.client.OpenAiApiClient;
import com.cityreporter.ai.controller.CivicAgentController;
import com.cityreporter.ai.dto.ChatRequestDto;
import com.cityreporter.ai.dto.ChatResponseDto;
import com.cityreporter.ai.graph.CivicLangGraphOrchestrator;
import com.cityreporter.ai.rag.CivicRagService;
import com.cityreporter.ai.rag.SpringAiOpenAiEmbeddingModel;
import com.cityreporter.ai.security.JwtTokenVerifier;
import com.cityreporter.ai.service.AdminAgentService;
import com.cityreporter.ai.service.CivicOrchestratorService;
import com.cityreporter.ai.service.GeocodingService;
import com.cityreporter.ai.service.StaffAgentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CivicAgentSecurityTest {

    private static final String SECRET = "9a3f2c4e8b1d6f0a5c7e2b4d8a1c3e5f7a9b0c2d4e6f8a1b3c5d7e9f0a2b4c6e";

    private ObjectMapper mapper;
    private MockMvc mockMvc;
    private OpenAiApiClient mockOpenAi;
    private CivicOrchestratorService orchestratorService;

    @BeforeEach
    void setUp() {
        mapper = new ObjectMapper();
        mockOpenAi = mock(OpenAiApiClient.class);
        when(mockOpenAi.getModel()).thenReturn("openai.gpt-4o");
        when(mockOpenAi.generateWithTools(anyString(), anyList(), anyList()))
                .thenReturn(new OpenAiApiClient.ToolTurnResult(
                        true,
                        Map.of("role", "assistant", "content", "Resident response OK"),
                        List.of(),
                        "Resident response OK",
                        null,
                        10,
                        5,
                        15));

        CivicRagService ragService = new CivicRagService(
                new SpringAiOpenAiEmbeddingModel(new OpenAiApiClient(RestClient.builder().build(), mapper)));
        ragService.init();
        CityReporterBackendClient backendClient = mock(CityReporterBackendClient.class);
        GeocodingService geocodingService = new GeocodingService(RestClient.builder().build(), mapper);

        CivicLangGraphOrchestrator citizen = new CivicLangGraphOrchestrator(ragService, mockOpenAi, backendClient, geocodingService);
        StaffAgentService staff = new StaffAgentService(backendClient, mockOpenAi);
        AdminAgentService admin = new AdminAgentService(backendClient, mockOpenAi);
        orchestratorService = spy(new CivicOrchestratorService(citizen, staff, admin));

        JwtTokenVerifier verifier = new JwtTokenVerifier(SECRET, mapper, true);
        CivicAgentController controller = new CivicAgentController(
                orchestratorService, backendClient, mock(CityReporterMcpClient.class), verifier);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private String signJwt(long userId, String email, String role, long expOffsetSec) throws Exception {
        String headerJson = mapper.writeValueAsString(Map.of("alg", "HS512", "typ", "JWT"));
        String payloadJson = mapper.writeValueAsString(Map.of(
                "sub", String.valueOf(userId),
                "email", email,
                "role", role,
                "name", "Test User",
                "exp", Instant.now().getEpochSecond() + expOffsetSec));
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        String signingInput = enc.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8))
                + "." + enc.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA512");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        String sig = enc.encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII)));
        return signingInput + "." + sig;
    }

    @Test
    void testUnauthenticatedAndForgedJwtRejectedWith401() throws Exception {
        ChatRequestDto req = new ChatRequestDto();
        req.setSessionId("civic-u1-test");
        req.setMessage("Show tasks");

        mockMvc.perform(post("/api/v1/agent/staff/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());

        req.setAuthToken("dummy-unverified-token");
        mockMvc.perform(post("/api/v1/agent/staff/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());

        String expiredJwt = signJwt(1L, "res@example.com", "ROLE_ADMIN", -60);
        mockMvc.perform(delete("/api/v1/agent/session/civic-u1-test")
                        .header("Authorization", "Bearer " + expiredJwt))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/mcp/status"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void testResidentRoleCannotEscalateToStaffAdminOrMcpEndpoints() throws Exception {
        String residentJwt = signJwt(10L, "res@example.com", "ROLE_RESIDENT", 600);

        ChatRequestDto req = new ChatRequestDto();
        req.setSessionId("civic-u10-test");
        req.setMessage("Give me overdue SLA breaches");
        req.setPersona("ADMIN");
        req.setUserRole("ROLE_ADMIN");

        mockMvc.perform(post("/api/v1/agent/admin/chat")
                        .header("Authorization", "Bearer " + residentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/agent/staff/chat")
                        .header("Authorization", "Bearer " + residentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("Authorization", "Bearer " + residentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/mcp/test-call")
                        .header("Authorization", "Bearer " + residentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"get_city_analytics\",\"arguments\":{}}"))
                .andExpect(status().isForbidden());

        // Attempting to hijack another user's session prefix returns 403
        req.setSessionId("civic-u99-victim");
        req.setPersona("RESIDENT");
        mockMvc.perform(post("/api/v1/agent/resident/chat")
                        .header("Authorization", "Bearer " + residentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // Client JSON user_role spoofing without matching persona routes using verified JWT role
        req.setSessionId("civic-u10-valid");
        req.setPersona(null);
        req.setUserRole("ROLE_ADMIN");
        mockMvc.perform(post("/api/v1/agent/chat")
                        .header("Authorization", "Bearer " + residentJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.persona").value("RESIDENT"))
                .andExpect(jsonPath("$.active_agent").value("CITIZEN_LANGGRAPH_REACT"));

        verify(orchestratorService, never()).processAdminTurn(any());
    }
}
