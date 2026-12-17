package com.cityreporter.ai.controller;

import com.cityreporter.ai.client.CityReporterBackendClient;
import com.cityreporter.ai.config.BengaluruGeography;
import com.cityreporter.ai.dto.ChatRequestDto;
import com.cityreporter.ai.dto.ChatResponseDto;
import com.cityreporter.ai.dto.UpvoteRequestDto;
import com.cityreporter.ai.security.JwtTokenVerifier;
import com.cityreporter.ai.security.JwtTokenVerifier.JwtVerificationException;
import com.cityreporter.ai.security.JwtTokenVerifier.VerifiedClaims;
import com.cityreporter.ai.service.CivicOrchestratorService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.Set;

@RestController
public class CivicAgentController {

    private final CivicOrchestratorService orchestratorService;
    private final CityReporterBackendClient backendClient;
    private final com.cityreporter.ai.client.CityReporterMcpClient mcpClient;
    private final JwtTokenVerifier jwtTokenVerifier;

    @Value("${openai.model:openai.gpt-4o}")
    private String modelName;

    @Autowired
    public CivicAgentController(CivicOrchestratorService orchestratorService,
                                CityReporterBackendClient backendClient,
                                com.cityreporter.ai.client.CityReporterMcpClient mcpClient,
                                JwtTokenVerifier jwtTokenVerifier) {
        this.orchestratorService = orchestratorService;
        this.backendClient = backendClient;
        this.mcpClient = mcpClient;
        this.jwtTokenVerifier = jwtTokenVerifier;
    }

    public CivicAgentController(CivicOrchestratorService orchestratorService,
                                CityReporterBackendClient backendClient,
                                com.cityreporter.ai.client.CityReporterMcpClient mcpClient) {
        this(orchestratorService, backendClient, mcpClient, null);
    }

    @GetMapping({"/", "/health"})
    public ResponseEntity<Map<String, Object>> healthCheck() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "cityreporter-ai-service",
                "framework", "LangGraph for Java (langgraph4j) + Spring AI",
                "model", modelName,
                "bbmp_bounds", Map.of(
                        "min_lat", BengaluruGeography.MIN_LAT,
                        "max_lat", BengaluruGeography.MAX_LAT,
                        "min_lon", BengaluruGeography.MIN_LON,
                        "max_lon", BengaluruGeography.MAX_LON
                )
        ));
    }

    @PostMapping("/api/v1/agent/chat")
    public ResponseEntity<ChatResponseDto> chatWithAssistant(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody ChatRequestDto request) {
        VerifiedClaims claims;
        try {
            claims = authenticate(authHeader, request.getAuthToken());
        } catch (JwtVerificationException e) {
            return unauthorizedChat(request, e.getMessage());
        }

        if (claims != null) {
            String requestedPersona = request.getPersona();
            if ("ADMIN".equalsIgnoreCase(requestedPersona) && !claims.isAdmin()) {
                return forbiddenChat(request, "Admin privileges are required to access Executive Admin Copilot.");
            }
            if ("STAFF".equalsIgnoreCase(requestedPersona)
                    && !jwtTokenVerifier.hasAnyRole(claims, Set.of("ROLE_STAFF", "ROLE_ADMIN"))) {
                return forbiddenChat(request, "Field Staff privileges are required to access Staff Copilot.");
            }
            if (!claims.isAdmin() && !orchestratorService.isSessionOwnedBy(request.getSessionId(), claims.userId())) {
                return forbiddenChat(request, "You do not have permission to access this chat session.");
            }
            applyVerifiedClaims(request, claims);
        }

        ChatResponseDto response = orchestratorService.processChatTurn(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping({"/api/v1/agent/resident/chat", "/api/v1/agent/citizen/chat"})
    public ResponseEntity<ChatResponseDto> chatWithResidentCopilot(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody ChatRequestDto request) {
        VerifiedClaims claims;
        try {
            claims = authenticate(authHeader, request.getAuthToken());
        } catch (JwtVerificationException e) {
            return unauthorizedChat(request, e.getMessage());
        }

        if (claims != null) {
            if (!claims.isAdmin() && !orchestratorService.isSessionOwnedBy(request.getSessionId(), claims.userId())) {
                return forbiddenChat(request, "You do not have permission to access this chat session.");
            }
            applyVerifiedClaims(request, claims);
        }

        ChatResponseDto response = orchestratorService.processResidentTurn(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/v1/agent/staff/chat")
    public ResponseEntity<ChatResponseDto> chatWithStaffCopilot(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody ChatRequestDto request) {
        VerifiedClaims claims;
        try {
            claims = authenticate(authHeader, request.getAuthToken());
        } catch (JwtVerificationException e) {
            return unauthorizedChat(request, e.getMessage());
        }

        if (claims != null) {
            if (!jwtTokenVerifier.hasAnyRole(claims, Set.of("ROLE_STAFF", "ROLE_ADMIN"))) {
                return forbiddenChat(request, "Field Staff privileges are required to access Staff Copilot.");
            }
            if (!claims.isAdmin() && !orchestratorService.isSessionOwnedBy(request.getSessionId(), claims.userId())) {
                return forbiddenChat(request, "You do not have permission to access this chat session.");
            }
            applyVerifiedClaims(request, claims);
        }

        ChatResponseDto response = orchestratorService.processStaffTurn(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/v1/agent/admin/chat")
    public ResponseEntity<ChatResponseDto> chatWithAdminCopilot(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody ChatRequestDto request) {
        VerifiedClaims claims;
        try {
            claims = authenticate(authHeader, request.getAuthToken());
        } catch (JwtVerificationException e) {
            return unauthorizedChat(request, e.getMessage());
        }

        if (claims != null) {
            if (!claims.isAdmin()) {
                return forbiddenChat(request, "Administrator privileges are required to access Admin Copilot.");
            }
            applyVerifiedClaims(request, claims);
        }

        ChatResponseDto response = orchestratorService.processAdminTurn(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/api/v1/agent/upvote")
    public ResponseEntity<Map<String, Object>> upvoteIssue(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @Valid @RequestBody UpvoteRequestDto request) {
        VerifiedClaims claims;
        try {
            claims = authenticate(authHeader, request.getAuthToken());
        } catch (JwtVerificationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "success", false,
                    "error", "Unauthorized: " + e.getMessage()
            ));
        }

        String token = claims != null ? claims.rawToken() : request.getAuthToken();
        if (token == null || token.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                    "success", false,
                    "error", "Authentication required to upvote issues."
            ));
        }
        if (claims != null && !claims.isAdmin() && request.getSessionId() != null
                && !orchestratorService.isSessionOwnedBy(request.getSessionId(), claims.userId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "success", false,
                    "error", "Forbidden: session ownership mismatch."
            ));
        }

        Map<String, Object> result = (mcpClient != null && mcpClient.isEnabled())
                ? mcpClient.upvoteCivicIssueDetails(request.getIssueId(), token)
                : (backendClient != null ? backendClient.toggleUpvoteDetails(request.getIssueId(), token) : Map.of("success", false));

        boolean success = Boolean.TRUE.equals(result.get("success"));
        boolean upvoted = Boolean.TRUE.equals(result.get("hasUserUpvoted"));
        if (success && request.getSessionId() != null && !request.getSessionId().isBlank()) {
            orchestratorService.clearSession(request.getSessionId());
        }

        Map<String, Object> body = new java.util.LinkedHashMap<>();
        body.put("success", success);
        body.put("issue_id", request.getIssueId());
        body.put("hasUserUpvoted", upvoted);
        if (result.get("upvoteCount") != null) {
            body.put("upvoteCount", result.get("upvoteCount"));
        }
        body.put("message", result.getOrDefault("message",
                success ? (upvoted ? "Upvote registered successfully" : "Upvote toggled off") : "Upvote failed"));
        return ResponseEntity.ok(body);
    }

    @GetMapping("/api/v1/mcp/status")
    public ResponseEntity<Map<String, Object>> getMcpStatus(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader) {
        VerifiedClaims claims;
        try {
            claims = authenticate(authHeader, null);
        } catch (JwtVerificationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        }
        if (claims != null && !claims.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "ROLE_ADMIN required"));
        }

        Map<String, Object> status = new java.util.LinkedHashMap<>();
        boolean enabled = mcpClient != null && mcpClient.isEnabled();
        status.put("mcpEnabled", enabled);
        status.put("mcpServerUrl", mcpClient != null ? mcpClient.getMcpUrl() : "N/A");

        if (enabled) {
            Map<String, Object> health = mcpClient.checkHealth();
            boolean isOnline = "UP".equalsIgnoreCase(String.valueOf(health.get("status")));
            status.put("mcpServerStatus", isOnline ? "ONLINE" : "OFFLINE");
            status.put("remoteHealth", health);
            try {
                status.put("toolsAvailable", mcpClient.listTools().stream().map(t -> t.get("name")).toList());
                status.put("resourcesAvailable", mcpClient.listResources().stream().map(r -> r.get("uri")).toList());
            } catch (Exception e) {
                status.put("discoveryWarning", e.getMessage());
            }
        } else {
            status.put("mcpServerStatus", "DISABLED");
        }

        return ResponseEntity.ok(status);
    }

    @PostMapping("/api/v1/mcp/test-call")
    public ResponseEntity<Map<String, Object>> testMcpCall(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @RequestBody Map<String, Object> request) {
        VerifiedClaims claims;
        try {
            claims = authenticate(authHeader, null);
        } catch (JwtVerificationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        }
        if (claims != null && !claims.isAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "ROLE_ADMIN required"));
        }

        String toolName = request.get("name") instanceof String s ? s : null;
        if (toolName == null || toolName.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "error", "Tool name is required"));
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> args = (request.get("arguments") instanceof Map)
                ? new java.util.LinkedHashMap<>((Map<String, Object>) request.get("arguments"))
                : new java.util.LinkedHashMap<>();
        if (claims != null && !args.containsKey("authToken")) {
            args.put("authToken", claims.rawToken());
        }

        Map<String, Object> response = new java.util.LinkedHashMap<>();
        response.put("tool", toolName);
        try {
            Object result = mcpClient.callTool(toolName, args);
            response.put("success", true);
            response.put("result", result);
        } catch (Exception e) {
            response.put("success", false);
            response.put("error", e.getMessage());
        }
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/api/v1/agent/session/{sessionId}")
    public ResponseEntity<Map<String, Object>> clearSessionState(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authHeader,
            @PathVariable String sessionId) {
        VerifiedClaims claims;
        try {
            claims = authenticate(authHeader, null);
        } catch (JwtVerificationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", e.getMessage()));
        }
        if (claims != null && !claims.isAdmin() && !orchestratorService.isSessionOwnedBy(sessionId, claims.userId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Session does not belong to authenticated user"));
        }
        orchestratorService.clearSession(sessionId);
        return ResponseEntity.ok(Map.of(
                "status", "CLEARED",
                "sessionId", sessionId
        ));
    }

    private VerifiedClaims authenticate(String authHeader, String bodyToken) {
        if (jwtTokenVerifier == null || !jwtTokenVerifier.isEnforceJwt()) {
            return null;
        }
        String candidate = (authHeader != null && !authHeader.isBlank()) ? authHeader : bodyToken;
        return jwtTokenVerifier.verify(candidate);
    }

    private void applyVerifiedClaims(ChatRequestDto request, VerifiedClaims claims) {
        request.setAuthToken(claims.rawToken());
        request.setUserId(claims.userId());
        request.setUserRole(claims.role());
        request.setUserEmail(claims.email());
        request.setUserName(claims.name());
    }

    private ResponseEntity<ChatResponseDto> unauthorizedChat(ChatRequestDto request, String message) {
        ChatResponseDto dto = new ChatResponseDto();
        dto.setSessionId(request.getSessionId());
        dto.setErrorMessage(message);
        dto.setReplyText("Authentication expired or invalid: " + message);
        dto.setComplete(false);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(dto);
    }

    private ResponseEntity<ChatResponseDto> forbiddenChat(ChatRequestDto request, String message) {
        ChatResponseDto dto = new ChatResponseDto();
        dto.setSessionId(request.getSessionId());
        dto.setErrorMessage(message);
        dto.setReplyText("Access denied: " + message);
        dto.setComplete(false);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(dto);
    }
}
