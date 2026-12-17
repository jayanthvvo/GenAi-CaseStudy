package com.cityreporter.ai.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.*;

@Component
public class CityReporterBackendClient {

    private static final Logger log = LoggerFactory.getLogger(CityReporterBackendClient.class);
    private final RestClient restClient;

    @Value("${cityreporter.backend.url:http://localhost:8082}")
    private String backendUrl = "http://localhost:8082";

    @Autowired
    public CityReporterBackendClient(@Qualifier("backendRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public CityReporterBackendClient(RestClient restClient, String backendUrl) {
        this.restClient = restClient;
        if (backendUrl != null && !backendUrl.isBlank()) {
            this.backendUrl = backendUrl;
        }
    }

    private String resolveUri(String relativePath) {
        if (relativePath.startsWith("http://") || relativePath.startsWith("https://")) {
            return relativePath;
        }
        String base = (backendUrl != null && !backendUrl.isBlank()) ? backendUrl.replaceAll("/+$", "") : "http://localhost:8082";
        String rel = relativePath.startsWith("/") ? relativePath : "/" + relativePath;
        return base + rel;
    }

    /**
     * @deprecated Consolidated into CityReporter-MCP-Server (Port 8085) tool: check_nearby_duplicates.
     * Use {@link CityReporterMcpClient#checkNearbyDuplicates(Double, Double, Integer, Double, String)} instead.
     */
    @Deprecated
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> checkNearbyDuplicates(Double lat, Double lon, Integer categoryId, Double radiusMeters, String token) {
        double radius = radiusMeters != null ? radiusMeters : 100.0;
        int catId = categoryId != null ? categoryId : 1;
        try {
            String uri = String.format(Locale.US, "%s?latitude=%.6f&longitude=%.6f&categoryId=%d&radiusMeters=%.2f",
                    resolveUri("/api/v1/issues/nearby"), lat, lon, catId, radius);

            var req = restClient.get().uri(uri);
            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null && response.get("data") instanceof List) {
                return (List<Map<String, Object>>) response.get("data");
            }
            return Collections.emptyList();
        } catch (Exception e) {
            log.warn("Failed to check nearby duplicates via GET, trying POST fallback: {}", e.getMessage());
            Map<String, Object> body = Map.of(
                    "latitude", lat,
                    "longitude", lon,
                    "categoryId", catId,
                    "radiusMeters", radius
            );

            var req = restClient.post()
                    .uri(resolveUri("/api/v1/issues/nearby"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body);

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null && response.get("data") instanceof List) {
                return (List<Map<String, Object>>) response.get("data");
            }
            return Collections.emptyList();
        }
    }

    /**
     * @deprecated Consolidated into CityReporter-MCP-Server (Port 8085) tool: submit_civic_complaint.
     * Use {@link CityReporterMcpClient#submitCivicComplaint(Map, String)} instead.
     */
    @Deprecated
    @SuppressWarnings("unchecked")
    public Map<String, Object> createIssue(Map<String, Object> payload, String token) {
        try {
            var req = restClient.post()
                    .uri(resolveUri("/api/v1/issues"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload);

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null && response.get("data") instanceof Map) {
                return (Map<String, Object>) response.get("data");
            }
            return response != null ? response : Collections.emptyMap();
        } catch (Exception e) {
            String detailedMsg = extractErrorMessage(e);
            log.warn("Failed to create issue in CityReporter backend: {}", detailedMsg);
            throw new RuntimeException("CityReporter issue creation failed: " + detailedMsg, e);
        }
    }

    private String extractErrorMessage(Exception e) {
        if (e instanceof RestClientResponseException rre) {
            int code = rre.getStatusCode().value();
            try {
                String body = rre.getResponseBodyAsString();
                if (body != null && !body.isBlank()) {
                    var m = java.util.regex.Pattern.compile("\"message\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
                    if (m.find()) {
                        return code + " - " + m.group(1);
                    }
                }
            } catch (Exception ignored) {}
            return code + " " + rre.getStatusText();
        }
        return e.getMessage() != null ? e.getMessage() : "Unknown backend communication error";
    }

    /**
     * @deprecated Consolidated into CityReporter-MCP-Server (Port 8085) tool: upvote_civic_issue.
     */
    @Deprecated
    public boolean toggleUpvote(Integer issueId, String token) {
        return Boolean.TRUE.equals(toggleUpvoteDetails(issueId, token).get("success"));
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> toggleUpvoteDetails(Integer issueId, String token) {
        try {
            var req = restClient.post()
                    .uri(resolveUri("/api/v1/issues/" + issueId + "/upvote"));

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            Map<String, Object> data = (response != null && response.get("data") instanceof Map)
                    ? new LinkedHashMap<>((Map<String, Object>) response.get("data"))
                    : new LinkedHashMap<>();
            data.put("success", true);
            return data;
        } catch (Exception e) {
            log.warn("Failed to toggle upvote on issue #{}: {}", issueId, e.getMessage());
            return Map.of("success", false, "error", extractBackendError(e));
        }
    }

    /**
     * @deprecated Consolidated into CityReporter-MCP-Server (Port 8085) tool: get_open_issues.
     */
    @Deprecated
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getUnresolvedIssues(String token) {
        try {
            var req = restClient.get()
                    .uri(resolveUri("/api/v1/admin/issues/unresolved"));

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null) {
                if (response.get("data") instanceof List) {
                    return (List<Map<String, Object>>) response.get("data");
                }
                if (response.get("content") instanceof List) {
                    return (List<Map<String, Object>>) response.get("content");
                }
            }
        } catch (Exception e) {
            log.warn("Failed to fetch admin unresolved issues, trying fallback /api/v1/issues/unresolved: {}", e.getMessage());
            try {
                var req = restClient.get()
                        .uri(resolveUri("/api/v1/issues/unresolved"));

                if (token != null && !token.isBlank()) {
                    req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
                }

                Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
                if (response != null) {
                    if (response.get("data") instanceof List) {
                        return (List<Map<String, Object>>) response.get("data");
                    }
                    if (response.get("content") instanceof List) {
                        return (List<Map<String, Object>>) response.get("content");
                    }
                }
            } catch (Exception ex) {
                log.warn("Fallback to /api/v1/issues/unresolved failed: {}", ex.getMessage());
            }
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getIssuesByStatus(String status, String token) {
        try {
            var req = restClient.get()
                    .uri(resolveUri("/api/v1/issues?status=" + status + "&size=50"));

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null) {
                if (response.get("content") instanceof List) {
                    return (List<Map<String, Object>>) response.get("content");
                }
                if (response.get("data") instanceof List) {
                    return (List<Map<String, Object>>) response.get("data");
                }
            }
        } catch (Exception e) {
            log.warn("Failed to fetch issues by status {}: {}", status, e.getMessage());
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAllIssues(String token) {
        try {
            var req = restClient.get()
                    .uri(resolveUri("/api/v1/issues?size=50"));

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null) {
                if (response.get("content") instanceof List) {
                    return (List<Map<String, Object>>) response.get("content");
                }
                if (response.get("data") instanceof List) {
                    return (List<Map<String, Object>>) response.get("data");
                }
            }
        } catch (Exception e) {
            log.warn("Failed to fetch all issues: {}", e.getMessage());
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getMyReports(String token) {
        try {
            var req = restClient.get()
                    .uri(resolveUri("/api/v1/issues/my-reports"));

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null) {
                if (response.get("content") instanceof List) {
                    return (List<Map<String, Object>>) response.get("content");
                }
                if (response.get("data") instanceof List) {
                    return (List<Map<String, Object>>) response.get("data");
                }
            }
        } catch (Exception e) {
            log.warn("Failed to fetch my reports from /my-reports, trying fallback /my: {}", e.getMessage());
            try {
                var req = restClient.get()
                        .uri(resolveUri("/api/v1/issues/my"));

                if (token != null && !token.isBlank()) {
                    req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
                }

                Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
                if (response != null) {
                    if (response.get("content") instanceof List) {
                        return (List<Map<String, Object>>) response.get("content");
                    }
                    if (response.get("data") instanceof List) {
                        return (List<Map<String, Object>>) response.get("data");
                    }
                }
            } catch (Exception ex) {
                log.warn("Fallback to /my failed: {}", ex.getMessage());
            }
        }
        return Collections.emptyList();
    }

    /**
     * @deprecated Consolidated into CityReporter-MCP-Server (Port 8085) tools: get_my_tasks, get_department_queue, get_overdue_tasks.
     */
    @Deprecated
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getStaffAssignedIssues(String scope, String token) {
        try {
            String sc = scope != null && !scope.isBlank() ? scope : "all";
            var req = restClient.get()
                    .uri(resolveUri("/api/v1/staff/assigned?scope=" + sc + "&size=50"));

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null) {
                if (response.get("content") instanceof List) {
                    return (List<Map<String, Object>>) response.get("content");
                }
                if (response.get("data") instanceof List) {
                    return (List<Map<String, Object>>) response.get("data");
                }
            }
        } catch (Exception e) {
            log.warn("Failed to fetch staff assigned issues: {}", e.getMessage());
        }
        return Collections.emptyList();
    }

    /**
     * @deprecated Consolidated into CityReporter-MCP-Server (Port 8085) tool: claim_ticket.
     */
    @Deprecated
    @SuppressWarnings("unchecked")
    public Map<String, Object> claimIssue(Long issueId, String token) {
        try {
            var req = restClient.post()
                    .uri(resolveUri("/api/v1/staff/claim/" + issueId));

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null && response.get("data") instanceof Map) {
                return (Map<String, Object>) response.get("data");
            }
            return response != null ? response : Collections.emptyMap();
        } catch (Exception e) {
            String cleanMsg = extractBackendError(e);
            log.warn("Failed to claim issue #{}: {}", issueId, cleanMsg);
            throw new RuntimeException(cleanMsg, e);
        }
    }

    /**
     * @deprecated Consolidated into CityReporter-MCP-Server (Port 8085) tool: update_ticket_status.
     */
    @Deprecated
    @SuppressWarnings("unchecked")
    public Map<String, Object> updateIssueStatus(Long issueId, String targetStatus, String reasonNote, String token) {
        return updateIssueStatus(issueId, targetStatus, reasonNote, null, null, null, token);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> updateIssueStatus(
            Long issueId,
            String targetStatus,
            String reasonNote,
            String resolutionNotes,
            String beforeImageKey,
            String afterImageKey,
            String token) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("targetStatus", targetStatus);
            if (reasonNote != null && !reasonNote.isBlank()) {
                body.put("reasonNote", reasonNote.trim());
            }
            if ("RESOLVED".equalsIgnoreCase(targetStatus)) {
                if (resolutionNotes != null && !resolutionNotes.isBlank()) {
                    body.put("resolutionNotes", resolutionNotes.trim());
                } else if (reasonNote != null && !reasonNote.isBlank()) {
                    body.put("resolutionNotes", reasonNote.trim());
                }
                if (beforeImageKey != null && !beforeImageKey.isBlank()) {
                    body.put("beforeImageKey", beforeImageKey.trim());
                }
                if (afterImageKey != null && !afterImageKey.isBlank()) {
                    body.put("afterImageKey", afterImageKey.trim());
                }
            }

            var req = restClient.patch()
                    .uri(resolveUri("/api/v1/issues/" + issueId + "/status"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body);

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null && response.get("data") instanceof Map) {
                return (Map<String, Object>) response.get("data");
            }
            return response != null ? response : Collections.emptyMap();
        } catch (Exception e) {
            String cleanMsg = extractBackendError(e);
            log.warn("Failed to update status for issue #{}: {}", issueId, cleanMsg);
            throw new RuntimeException(cleanMsg, e);
        }
    }

    /**
     * @deprecated Consolidated into CityReporter-MCP-Server (Port 8085) tool: get_city_analytics.
     */
    @Deprecated
    @SuppressWarnings("unchecked")
    public Map<String, Object> getDashboardAnalytics(String token) {
        try {
            var req = restClient.get()
                    .uri(resolveUri("/api/v1/admin/analytics/dashboard"));

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null && response.get("data") instanceof Map) {
                return (Map<String, Object>) response.get("data");
            }
            return response != null ? response : Collections.emptyMap();
        } catch (Exception e) {
            log.warn("Failed to fetch dashboard analytics: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAdminUsers(String token) {
        try {
            var req = restClient.get()
                    .uri(resolveUri("/api/v1/admin/users"));

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null && response.get("data") instanceof List) {
                return (List<Map<String, Object>>) response.get("data");
            }
        } catch (Exception e) {
            log.warn("Failed to fetch admin users: {}", e.getMessage());
        }
        return Collections.emptyList();
    }

    /**
     * @deprecated Consolidated into CityReporter-MCP-Server (Port 8085) tool: assign_ticket.
     */
    @Deprecated
    @SuppressWarnings("unchecked")
    public Map<String, Object> assignIssue(Long issueId, Long departmentId, Long staffId, String notes, String token) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("departmentId", departmentId);
            if (staffId != null) body.put("assignedStaffId", staffId);
            body.put("notes", notes != null ? notes : "Assigned via Admin AI Copilot");

            var req = restClient.post()
                    .uri(resolveUri("/api/v1/issues/" + issueId + "/assign"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body);

            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }

            Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
            if (response != null && response.get("data") instanceof Map) {
                return (Map<String, Object>) response.get("data");
            }
            return response != null ? response : Collections.emptyMap();
        } catch (Exception e) {
            String cleanMsg = extractBackendError(e);
            log.warn("Failed to assign issue #{}: {}", issueId, cleanMsg);
            throw new RuntimeException(cleanMsg, e);
        }
    }

    public String extractBackendError(Exception e) {
        if (e instanceof org.springframework.web.client.RestClientResponseException rre) {
            try {
                String body = rre.getResponseBodyAsString();
                if (body != null && !body.isBlank()) {
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"message\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
                    if (m.find()) {
                        return m.group(1);
                    }
                    java.util.regex.Matcher m2 = java.util.regex.Pattern.compile("\"error\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
                    if (m2.find()) {
                        return m2.group(1);
                    }
                }
            } catch (Exception ignored) {}
        }
        return e.getMessage() != null ? e.getMessage() : "Unknown backend error";
    }

    public void saveChatTurn(Map<String, Object> turnPayload) {
        saveChatTurn(turnPayload, null);
    }

    public void saveChatTurn(Map<String, Object> turnPayload, String token) {
        try {
            var req = restClient.post()
                    .uri(resolveUri("/api/v1/chat/turn"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(turnPayload);
            if (token != null && !token.isBlank()) {
                req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
            }
            req.retrieve().toBodilessEntity();
            log.info("Persisted chat turn for session {}", turnPayload.get("sessionId"));
        } catch (Exception e) {
            log.debug("Notice: chat turn persistence skipped (backend offline or unavailable): {}", e.getMessage());
        }
    }

    public void sendTelemetry(Map<String, Object> telemetryPayload) {
        try {
            restClient.post()
                    .uri(resolveUri("/api/v1/agent/telemetry"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(telemetryPayload)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.debug("Telemetry logging skipped: {}", e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getCategories() {
        try {
            Map<String, Object> response = restClient.get()
                    .uri(resolveUri("/api/v1/categories"))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (response != null && response.get("data") instanceof List<?> list) {
                return (List<Map<String, Object>>) list;
            }
        } catch (Exception e) {
            log.warn("Failed to fetch categories: {}", e.getMessage());
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getDepartments() {
        try {
            Map<String, Object> response = restClient.get()
                    .uri(resolveUri("/api/v1/departments"))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            if (response != null && response.get("data") instanceof List<?> list) {
                return (List<Map<String, Object>>) list;
            }
        } catch (Exception e) {
            log.warn("Failed to fetch departments: {}", e.getMessage());
        }
        return Collections.emptyList();
    }

    private String formatBearer(String token) {
        if (token.startsWith("Bearer ") || token.startsWith("bearer ")) {
            return token;
        }
        return "Bearer " + token;
    }
}
