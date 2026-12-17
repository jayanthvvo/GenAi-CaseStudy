package com.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcp.client.BackendRestClient;
import com.mcp.controller.McpJsonRpcController;
import com.mcp.model.McpToolResult;
import com.mcp.security.McpJwtVerifier;
import com.mcp.service.ResourceRegistry;
import com.mcp.service.ToolRegistry;
import com.mcp.tools.ExecutiveAdminTools;
import com.mcp.tools.FieldStaffTools;
import com.mcp.tools.ResidentCivicTools;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class McpSecurityAndProtocolTest {

    private static final String SECRET = "9a3f2c4e8b1d6f0a5c7e2b4d8a1c3e5f7a9b0c2d4e6f8a1b3c5d7e9f0a2b4c6e";

    private ObjectMapper mapper;
    private ToolRegistry toolRegistry;
    private BackendRestClient mockBackendClient;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mapper = new ObjectMapper();
        toolRegistry = new ToolRegistry();
        mockBackendClient = mock(BackendRestClient.class);
        when(mockBackendClient.extractErrorMessage(any())).thenAnswer(inv -> ((Exception) inv.getArgument(0)).getMessage());
        McpJwtVerifier verifier = new McpJwtVerifier(SECRET, mapper, true);

        new ExecutiveAdminTools(toolRegistry, mockBackendClient, mapper, verifier).registerTools();
        new FieldStaffTools(toolRegistry, mockBackendClient, mapper, verifier).registerTools();
        new ResidentCivicTools(toolRegistry, mockBackendClient, mapper, verifier).registerTools();

        McpJsonRpcController controller = new McpJsonRpcController(toolRegistry, new ResourceRegistry(), mapper);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    private String signJwt(long userId, String role) throws Exception {
        String headerJson = mapper.writeValueAsString(Map.of("alg", "HS512", "typ", "JWT"));
        String payloadJson = mapper.writeValueAsString(Map.of(
                "sub", String.valueOf(userId),
                "role", role,
                "exp", Instant.now().getEpochSecond() + 600));
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        String signingInput = enc.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8))
                + "." + enc.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        Mac mac = Mac.getInstance("HmacSHA512");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
        String sig = enc.encodeToString(mac.doFinal(signingInput.getBytes(StandardCharsets.US_ASCII)));
        return signingInput + "." + sig;
    }

    @Test
    void testRequiredParamsAndRoleJwtEnforcedAcrossAllTools() throws Exception {
        // Missing required authToken caught by ToolRegistry before execution
        McpToolResult missingToken = toolRegistry.callTool("get_city_analytics", Map.of());
        assertTrue(missingToken.isIsError());
        assertTrue(String.valueOf(missingToken.getContent().get(0).get("text"))
                .contains("Missing required parameter 'authToken'"));

        String residentJwt = signJwt(5L, "ROLE_RESIDENT");

        // Resident JWT cannot invoke Admin or Staff MCP tools
        McpToolResult adminDenied = toolRegistry.callTool("get_city_analytics", Map.of("authToken", residentJwt));
        assertTrue(adminDenied.isIsError());
        assertTrue(String.valueOf(adminDenied.getContent().get(0).get("text")).contains("Forbidden"));

        McpToolResult staffDenied = toolRegistry.callTool("get_my_tasks", Map.of("authToken", residentJwt));
        assertTrue(staffDenied.isIsError());
        assertTrue(String.valueOf(staffDenied.getContent().get(0).get("text")).contains("Forbidden"));

        // Forged JWT cannot invoke authenticated Resident tool
        McpToolResult forged = toolRegistry.callTool("upvote_civic_issue", Map.of("issueId", 10, "authToken", "fake.jwt.token"));
        assertTrue(forged.isIsError());

        verify(mockBackendClient, never()).getDashboardAnalytics(any());
        verify(mockBackendClient, never()).getStaffAssignedIssues(any(), any());
        verify(mockBackendClient, never()).toggleUpvoteDetails(any(), any());
    }

    @Test
    void testNonStringParamsReturnJsonRpcInvalidParamsInsteadOf500() throws Exception {
        mockMvc.perform(post("/mcp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":123}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error.code").value(-32602));

        mockMvc.perform(post("/mcp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"get_city_analytics\",\"arguments\":[]}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error.code").value(-32602));

        mockMvc.perform(post("/mcp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"resources/read\",\"params\":{\"uri\":\"civic://nonexistent\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error.code").value(-32002));
    }
}
