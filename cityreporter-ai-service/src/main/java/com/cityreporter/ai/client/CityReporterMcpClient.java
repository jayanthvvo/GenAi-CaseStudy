package com.cityreporter.ai.client;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@Component
public class CityReporterMcpClient {

    private static final Logger log = LoggerFactory.getLogger(CityReporterMcpClient.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final AtomicLong requestIdSeq = new AtomicLong(1);

    @Value("${cityreporter.mcp.enabled:true}")
    private boolean mcpEnabled = true;

    @Value("${cityreporter.mcp.url:http://localhost:8085/mcp}")
    private String mcpUrl = "http://localhost:8085/mcp";

    public CityReporterMcpClient(@Qualifier("generalRestClient") RestClient restClient, ObjectMapper objectMapper) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
    }

    public boolean isEnabled() {
        return mcpEnabled;
    }

    public String getMcpUrl() {
        return mcpUrl;
    }

    /**
     * Inspects the health of the remote MCP Server
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> checkHealth() {
        try {
            String healthUrl = mcpUrl.replaceFirst("/mcp.*$", "") + "/api/mcp/health";
            Map<String, Object> resp = restClient.get()
                    .uri(healthUrl)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return resp != null ? resp : Collections.emptyMap();
        } catch (Exception e) {
            log.debug("MCP Server health check failed: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * Dispatches a standard JSON-RPC 2.0 call to the MCP Server
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> executeJsonRpc(String method, Map<String, Object> params) {
        if (!mcpEnabled) {
            throw new IllegalStateException("MCP client is disabled (cityreporter.mcp.enabled=false)");
        }

        long reqId = requestIdSeq.getAndIncrement();
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("jsonrpc", "2.0");
        request.put("id", reqId);
        request.put("method", method);
        request.put("params", params != null ? params : Collections.emptyMap());

        try {
            Map<String, Object> response = restClient.post()
                    .uri(mcpUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            if (response == null) {
                throw new RuntimeException("Null response from MCP server at " + mcpUrl);
            }

            if (response.containsKey("error") && response.get("error") instanceof Map err) {
                String errMsg = String.valueOf(err.getOrDefault("message", "MCP execution error"));
                throw new RuntimeException("MCP Error: " + errMsg);
            }

            return (Map<String, Object>) response.get("result");
        } catch (Exception e) {
            log.warn("MCP request '{}' failed against {}: {}", method, mcpUrl, e.getMessage());
            throw new RuntimeException("MCP Call Failed: " + e.getMessage(), e);
        }
    }

    /**
     * Queries tools/list from the MCP Server
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> listTools() {
        Map<String, Object> result = executeJsonRpc("tools/list", Collections.emptyMap());
        if (result != null && result.get("tools") instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }

    /**
     * Queries resources/list from the MCP Server
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> listResources() {
        Map<String, Object> result = executeJsonRpc("resources/list", Collections.emptyMap());
        if (result != null && result.get("resources") instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }

    /**
     * Reads a resource content from the MCP Server via resources/read
     */
    @SuppressWarnings("unchecked")
    public String readResource(String uri) {
        Map<String, Object> result = executeJsonRpc("resources/read", Map.of("uri", uri));
        if (result != null && result.get("contents") instanceof List list && !list.isEmpty()) {
            if (list.get(0) instanceof Map map) {
                return String.valueOf(map.getOrDefault("text", ""));
            }
        }
        return "";
    }

    /**
     * Executes tools/call on the MCP Server
     */
    @SuppressWarnings("unchecked")
    public Object callTool(String toolName, Map<String, Object> arguments) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("name", toolName);
        params.put("arguments", arguments != null ? arguments : Collections.emptyMap());

        Map<String, Object> result = executeJsonRpc("tools/call", params);
        if (result == null) {
            throw new RuntimeException("Empty result from tool " + toolName);
        }

        boolean isError = Boolean.TRUE.equals(result.get("isError"));
        String rawText = "";

        if (result.get("content") instanceof List contentList && !contentList.isEmpty()) {
            if (contentList.get(0) instanceof Map item) {
                rawText = String.valueOf(item.getOrDefault("text", ""));
            }
        }

        if (isError) {
            throw new RuntimeException(rawText.isBlank() ? "Tool execution error" : rawText);
        }

        // Parse JSON content if possible
        if (rawText != null && !rawText.isBlank()) {
            String trimmed = rawText.trim();
            if ((trimmed.startsWith("{") && trimmed.endsWith("}")) || (trimmed.startsWith("[") && trimmed.endsWith("]"))) {
                try {
                    return objectMapper.readValue(trimmed, Object.class);
                } catch (Exception ignored) {
                    // fall through and return rawText
                }
            }
        }

        return rawText;
    }

    // ==========================================
    // SPECIALIZED DOMAIN HELPER METHODS
    // ==========================================

    private Map<String, Object> tokenArgs(String token) {
        Map<String, Object> args = new HashMap<>();
        if (token != null) {
            args.put("authToken", token);
        }
        return args;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> claimTicket(Long issueId, String token) {
        Map<String, Object> args = tokenArgs(token);
        args.put("issueId", issueId);
        Object out = callTool("claim_ticket", args);
        if (out instanceof Map map) {
            return (Map<String, Object>) map;
        }
        return Collections.emptyMap();
    }

    public Map<String, Object> updateTicketStatus(Long issueId, String targetStatus, String reasonNote, String token) {
        return updateTicketStatus(issueId, targetStatus, reasonNote, null, null, null, token);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> updateTicketStatus(
            Long issueId,
            String targetStatus,
            String reasonNote,
            String resolutionNotes,
            String beforeImageKey,
            String afterImageKey,
            String token) {
        Map<String, Object> args = tokenArgs(token);
        args.put("issueId", issueId);
        args.put("targetStatus", targetStatus);
        if (reasonNote != null && !reasonNote.isBlank()) args.put("reasonNote", reasonNote);
        if (resolutionNotes != null && !resolutionNotes.isBlank()) args.put("resolutionNotes", resolutionNotes);
        if (beforeImageKey != null && !beforeImageKey.isBlank()) args.put("beforeImageKey", beforeImageKey);
        if (afterImageKey != null && !afterImageKey.isBlank()) args.put("afterImageKey", afterImageKey);

        Object out = callTool("update_ticket_status", args);
        if (out instanceof Map map) {
            return (Map<String, Object>) map;
        }
        return Collections.emptyMap();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getDepartmentQueue(String token) {
        Object out = callTool("get_department_queue", tokenArgs(token));
        if (out instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getMyTasks(String token) {
        Object out = callTool("get_my_tasks", tokenArgs(token));
        if (out instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getOverdueTasks(String token) {
        Object out = callTool("get_overdue_tasks", tokenArgs(token));
        if (out instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getCityAnalytics(String token) {
        Object out = callTool("get_city_analytics", tokenArgs(token));
        if (out instanceof Map map) {
            return (Map<String, Object>) map;
        }
        return Collections.emptyMap();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getUnassignedTriage(String token) {
        Object out = callTool("get_unassigned_triage", tokenArgs(token));
        if (out instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getOverdueSlaBreaches(String token) {
        Object out = callTool("get_overdue_sla_breaches", tokenArgs(token));
        if (out instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getStaffDirectory(String token) {
        Object out = callTool("get_staff_directory", tokenArgs(token));
        if (out instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> assignTicket(Long issueId, Long deptId, Long staffId, String notes, String token) {
        Map<String, Object> args = tokenArgs(token);
        args.put("issueId", issueId);
        args.put("departmentId", deptId);
        if (staffId != null) args.put("staffId", staffId);
        args.put("notes", notes != null ? notes : "Assigned via MCP");

        Object out = callTool("assign_ticket", args);
        if (out instanceof Map map) {
            return (Map<String, Object>) map;
        }
        return Collections.emptyMap();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getOpenIssues(String token) {
        Object out = callTool("get_open_issues", tokenArgs(token));
        if (out instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> checkNearbyDuplicates(Double lat, Double lon, Integer catId, Double radius, String token) {
        Map<String, Object> args = tokenArgs(token);
        args.put("latitude", lat);
        args.put("longitude", lon);
        if (catId != null) args.put("categoryId", catId);
        if (radius != null) args.put("radiusMeters", radius);

        Object out = callTool("check_nearby_duplicates", args);
        if (out instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> submitCivicComplaint(Map<String, Object> payload, String token) {
        Map<String, Object> args = new HashMap<>(payload != null ? payload : Collections.emptyMap());
        if (token != null) args.put("authToken", token);
        Object out = callTool("submit_civic_complaint", args);
        if (out instanceof Map map) {
            return (Map<String, Object>) map;
        }
        return Collections.emptyMap();
    }

    public boolean upvoteCivicIssue(Integer issueId, String token) {
        Map<String, Object> details = upvoteCivicIssueDetails(issueId, token);
        return Boolean.TRUE.equals(details.get("success"));
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> upvoteCivicIssueDetails(Integer issueId, String token) {
        try {
            Map<String, Object> args = tokenArgs(token);
            args.put("issueId", issueId);
            Object out = callTool("upvote_civic_issue", args);
            if (out instanceof Map map) {
                return new LinkedHashMap<>((Map<String, Object>) map);
            }
            return Collections.emptyMap();
        } catch (Exception e) {
            log.warn("MCP upvoteCivicIssue failed: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getMyReportedIssues(String token) {
        Object out = callTool("get_my_reported_issues", tokenArgs(token));
        if (out instanceof List list) {
            return (List<Map<String, Object>>) list;
        }
        return Collections.emptyList();
    }
}
