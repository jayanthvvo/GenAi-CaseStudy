package com.mcp.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.*;

@Component
public class BackendRestClient {

    private static final Logger log = LoggerFactory.getLogger(BackendRestClient.class);

    private final RestClient restClient;
    private final String backendUrl;

    public BackendRestClient(@Value("${backend.base-url:http://localhost:8082}") String backendUrl) {
        this.backendUrl = backendUrl.replaceAll("/+$", "");
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory();
        factory.setReadTimeout(Duration.ofSeconds(20));
        this.restClient = RestClient.builder()
                .baseUrl(this.backendUrl)
                .requestFactory(factory)
                .build();
    }

    private String formatBearer(String token) {
        if (token == null || token.isBlank()) return "";
        String trimmed = token.trim();
        if (trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return "Bearer " + trimmed.substring(7).trim();
        }
        return "Bearer " + trimmed;
    }

    public String extractErrorMessage(Exception e) {
        if (e instanceof RestClientResponseException rre) {
            try {
                String body = rre.getResponseBodyAsString();
                if (body != null && !body.isBlank()) {
                    var m = java.util.regex.Pattern.compile("\"message\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
                    if (m.find()) return m.group(1);
                    var m2 = java.util.regex.Pattern.compile("\"error\"\\s*:\\s*\"([^\"]+)\"").matcher(body);
                    if (m2.find()) return m2.group(1);
                }
            } catch (Exception ignored) {}
        }
        return e.getMessage() != null ? e.getMessage() : "Unknown backend communication error";
    }

    // ==========================================
    // FIELD STAFF BACKEND ENDPOINTS
    // ==========================================

    @SuppressWarnings("unchecked")
    public Map<String, Object> claimIssue(Long issueId, String token) {
        var req = restClient.post()
                .uri("/api/v1/staff/claim/" + issueId);
        if (token != null && !token.isBlank()) {
            req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
        }
        Map<String, Object> resp = req.retrieve().body(new ParameterizedTypeReference<>() {});
        if (resp != null && resp.get("data") instanceof Map) {
            return (Map<String, Object>) resp.get("data");
        }
        return resp != null ? resp : Collections.emptyMap();
    }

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
                .uri("/api/v1/issues/" + issueId + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
        if (token != null && !token.isBlank()) {
            req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
        }
        Map<String, Object> resp = req.retrieve().body(new ParameterizedTypeReference<>() {});
        if (resp != null && resp.get("data") instanceof Map) {
            return (Map<String, Object>) resp.get("data");
        }
        return resp != null ? resp : Collections.emptyMap();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getStaffAssignedIssues(String scope, String token) {
        String sc = (scope != null && !scope.isBlank()) ? scope : "me";
        var req = restClient.get()
                .uri("/api/v1/staff/assigned?scope=" + sc + "&size=100");
        if (token != null && !token.isBlank()) {
            req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
        }
        Map<String, Object> resp = req.retrieve().body(new ParameterizedTypeReference<>() {});
        if (resp != null) {
            if (resp.get("content") instanceof List) {
                return (List<Map<String, Object>>) resp.get("content");
            }
            if (resp.get("data") instanceof List) {
                return (List<Map<String, Object>>) resp.get("data");
            }
        }
        return Collections.emptyList();
    }

    // ==========================================
    // EXECUTIVE ADMIN BACKEND ENDPOINTS
    // ==========================================

    @SuppressWarnings("unchecked")
    public Map<String, Object> getDashboardAnalytics(String token) {
        var req = restClient.get()
                .uri("/api/v1/admin/analytics/dashboard");
        if (token != null && !token.isBlank()) {
            req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
        }
        Map<String, Object> resp = req.retrieve().body(new ParameterizedTypeReference<>() {});
        if (resp != null && resp.get("data") instanceof Map) {
            return (Map<String, Object>) resp.get("data");
        }
        return resp != null ? resp : Collections.emptyMap();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getUnresolvedIssues(String token) {
        var req = restClient.get()
                .uri("/api/v1/admin/issues/unresolved");
        if (token != null && !token.isBlank()) {
            req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
        }
        Map<String, Object> resp = req.retrieve().body(new ParameterizedTypeReference<>() {});
        if (resp != null) {
            if (resp.get("data") instanceof List) {
                return (List<Map<String, Object>>) resp.get("data");
            }
            if (resp.get("content") instanceof List) {
                return (List<Map<String, Object>>) resp.get("content");
            }
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getAdminUsers(String token) {
        var req = restClient.get()
                .uri("/api/v1/admin/users");
        if (token != null && !token.isBlank()) {
            req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
        }
        Map<String, Object> resp = req.retrieve().body(new ParameterizedTypeReference<>() {});
        if (resp != null && resp.get("data") instanceof List) {
            return (List<Map<String, Object>>) resp.get("data");
        }
        return Collections.emptyList();
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> assignIssue(Long issueId, Long departmentId, Long staffId, String notes, String token) {
        Map<String, Object> body = new HashMap<>();
        body.put("departmentId", departmentId);
        if (staffId != null) body.put("assignedStaffId", staffId);
        body.put("notes", notes != null ? notes : "Assigned via MCP Server");

        var req = restClient.post()
                .uri("/api/v1/issues/" + issueId + "/assign")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
        if (token != null && !token.isBlank()) {
            req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
        }
        Map<String, Object> resp = req.retrieve().body(new ParameterizedTypeReference<>() {});
        if (resp != null && resp.get("data") instanceof Map) {
            return (Map<String, Object>) resp.get("data");
        }
        return resp != null ? resp : Collections.emptyMap();
    }

    // ==========================================
    // RESIDENT CIVIC BACKEND ENDPOINTS
    // ==========================================

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> checkNearbyDuplicates(Double lat, Double lon, Integer categoryId, Double radiusMeters, String token) {
        double radius = radiusMeters != null ? radiusMeters : 100.0;
        int catId = categoryId != null ? categoryId : 1;
        try {
            String uri = String.format(Locale.US, "/api/v1/issues/nearby?latitude=%.6f&longitude=%.6f&categoryId=%d&radiusMeters=%.2f",
                    lat, lon, catId, radius);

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
            log.warn("GET /api/v1/issues/nearby failed: {}, attempting POST fallback", e.getMessage());
            Map<String, Object> body = Map.of(
                    "latitude", lat,
                    "longitude", lon,
                    "categoryId", catId,
                    "radiusMeters", radius
            );
            var req = restClient.post()
                    .uri("/api/v1/issues/nearby")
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

    @SuppressWarnings("unchecked")
    public Map<String, Object> createIssue(Map<String, Object> payload, String token) {
        var req = restClient.post()
                .uri("/api/v1/issues")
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
    }

    public boolean toggleUpvote(Integer issueId, String token) {
        Map<String, Object> res = toggleUpvoteDetails(issueId, token);
        return !res.isEmpty() || res != null;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> toggleUpvoteDetails(Integer issueId, String token) {
        var req = restClient.post()
                .uri("/api/v1/issues/" + issueId + "/upvote");
        if (token != null && !token.isBlank()) {
            req.header(HttpHeaders.AUTHORIZATION, formatBearer(token));
        }
        Map<String, Object> response = req.retrieve().body(new ParameterizedTypeReference<>() {});
        if (response != null && response.get("data") instanceof Map) {
            return (Map<String, Object>) response.get("data");
        }
        return response != null ? response : Collections.emptyMap();
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getMyReports(String token) {
        var req = restClient.get()
                .uri("/api/v1/issues/my-reports?size=50");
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
        return Collections.emptyList();
    }
}
