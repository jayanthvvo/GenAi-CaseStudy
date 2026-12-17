package com.mcp.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mcp.client.BackendRestClient;
import com.mcp.model.McpTool;
import com.mcp.model.McpToolResult;
import com.mcp.security.McpJwtVerifier;
import com.mcp.service.McpToolHandler;
import com.mcp.service.ToolRegistry;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class ResidentCivicTools {

    private static final Logger log = LoggerFactory.getLogger(ResidentCivicTools.class);

    private final ToolRegistry toolRegistry;
    private final BackendRestClient backendClient;
    private final ObjectMapper objectMapper;
    private final McpJwtVerifier jwtVerifier;

    @Autowired
    public ResidentCivicTools(ToolRegistry toolRegistry, BackendRestClient backendClient,
                              ObjectMapper objectMapper, McpJwtVerifier jwtVerifier) {
        this.toolRegistry = toolRegistry;
        this.backendClient = backendClient;
        this.objectMapper = objectMapper;
        this.jwtVerifier = jwtVerifier;
    }

    public ResidentCivicTools(ToolRegistry toolRegistry, BackendRestClient backendClient, ObjectMapper objectMapper) {
        this(toolRegistry, backendClient, objectMapper, null);
    }

    private String requireUserToken(Map<String, Object> args) {
        Object tokenObj = args.get("authToken");
        String token = tokenObj instanceof String s ? s : null;
        if (token == null || token.isBlank()) {
            throw new SecurityException("Citizen JWT authToken is required");
        }
        if (jwtVerifier != null) {
            jwtVerifier.requireValidToken(token, null);
        }
        return token;
    }

    @PostConstruct
    public void registerTools() {
        registerCheckNearbyDuplicates();
        registerSubmitCivicComplaint();
        registerUpvoteCivicIssue();
        registerGetMyReportedIssues();
    }

    // 1. check_nearby_duplicates
    private void registerCheckNearbyDuplicates() {
        McpTool tool = McpTool.builder("check_nearby_duplicates")
                .description("Detects existing reported issues within a geographic radius in Bengaluru to prevent duplicate ticket creation.")
                .addProperty("latitude", "number", "Geographic latitude in Bengaluru", true)
                .addProperty("longitude", "number", "Geographic longitude in Bengaluru", true)
                .addProperty("categoryId", "integer", "Civic category ID (1: Roads & Potholes, 2: Electrical & Streetlights, 3: Sanitation & Garbage, 4: Water & Drainage)", false)
                .addProperty("radiusMeters", "number", "Search radius in meters (default: 100.0)", false)
                .addProperty("authToken", "string", "Optional user auth token", false)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    Object latObj = args.get("latitude");
                    Object lonObj = args.get("longitude");
                    if (latObj == null || lonObj == null) {
                        return McpToolResult.error("Parameters 'latitude' and 'longitude' are required");
                    }
                    Double lat = Double.valueOf(String.valueOf(latObj));
                    Double lon = Double.valueOf(String.valueOf(lonObj));

                    Integer catId = args.get("categoryId") != null ? Integer.valueOf(String.valueOf(args.get("categoryId"))) : 1;
                    Double radius = args.get("radiusMeters") != null ? Double.valueOf(String.valueOf(args.get("radiusMeters"))) : 100.0;
                    Object tokenObj = args.get("authToken");
                    String token = tokenObj instanceof String s ? s : null;

                    List<Map<String, Object>> duplicates = backendClient.checkNearbyDuplicates(lat, lon, catId, radius, token);
                    if (duplicates != null) {
                        duplicates = duplicates.stream().filter(d -> {
                            Object statusObj = d.get("status");
                            if (statusObj == null) return true;
                            String st = String.valueOf(statusObj).toUpperCase().trim();
                            return !st.equals("RESOLVED") && !st.equals("CLOSED") && !st.equals("REJECTED");
                        }).collect(java.util.stream.Collectors.toList());
                    }
                    return McpToolResult.json(duplicates, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in check_nearby_duplicates: {}", msg);
                    return McpToolResult.error("Failed to check duplicates: " + msg);
                }
            }
        });
    }

    // 2. submit_civic_complaint
    private void registerSubmitCivicComplaint() {
        McpTool tool = McpTool.builder("submit_civic_complaint")
                .description("Submits a verified civic grievance to the municipal database with location, category, and description.")
                .addProperty("title", "string", "Concise title of the civic grievance", true)
                .addProperty("description", "string", "Detailed description of the issue", true)
                .addProperty("categoryId", "integer", "Civic category ID (1: Roads & Potholes, 2: Electrical & Streetlights, 3: Sanitation & Garbage, 4: Water & Drainage)", true)
                .addProperty("latitude", "number", "Latitude coordinate", true)
                .addProperty("longitude", "number", "Longitude coordinate", true)
                .addProperty("address", "string", "Bengaluru street/landmark address", false)
                .addProperty("addressText", "string", "Bengaluru street/landmark address", false)
                .addProperty("priority", "string", "Priority level (LOW, MEDIUM, HIGH, CRITICAL)", false)
                .addProperty("attachmentKeys", "array", "Optional list of uploaded photo attachment keys", false)
                .addProperty("authToken", "string", "JWT Bearer token of the reporting citizen", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    String token = requireUserToken(args);

                    Map<String, Object> payload = new HashMap<>();
                    payload.put("title", args.get("title"));
                    payload.put("description", args.get("description"));
                    payload.put("categoryId", args.get("categoryId"));
                    payload.put("latitude", args.get("latitude"));
                    payload.put("longitude", args.get("longitude"));

                    Object address = args.get("addressText") != null ? args.get("addressText") : args.get("address");
                    payload.put("addressText", address != null ? address : "Bengaluru, Karnataka");

                    if (args.get("priority") != null) {
                        payload.put("priority", String.valueOf(args.get("priority")).trim().toUpperCase());
                    }
                    if (args.get("attachmentKeys") != null) {
                        payload.put("attachmentKeys", args.get("attachmentKeys"));
                    }

                    Map<String, Object> result = backendClient.createIssue(payload, token);
                    return McpToolResult.json(result, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in submit_civic_complaint: {}", msg);
                    return McpToolResult.error("Submission failed: " + msg);
                }
            }
        });
    }

    // 3. upvote_civic_issue
    private void registerUpvoteCivicIssue() {
        McpTool tool = McpTool.builder("upvote_civic_issue")
                .description("Registers a citizen upvote on an existing reported civic issue to increase repair priority.")
                .addProperty("issueId", "integer", "ID of the issue to upvote", true)
                .addProperty("authToken", "string", "JWT Bearer token of the resident", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    Object idObj = args.get("issueId");
                    if (idObj == null) return McpToolResult.error("Parameter 'issueId' is required");
                    Integer issueId = Integer.valueOf(String.valueOf(idObj));
                    String token = requireUserToken(args);

                    Map<String, Object> voteData = backendClient.toggleUpvoteDetails(issueId, token);
                    boolean upvoted = Boolean.TRUE.equals(voteData.get("hasUserUpvoted"));
                    Map<String, Object> res = new HashMap<>(voteData);
                    res.put("success", true);
                    res.put("issueId", issueId);
                    res.put("hasUserUpvoted", upvoted);
                    res.put("message", upvoted ? "Upvote registered successfully" : "Upvote toggled off");
                    return McpToolResult.json(res, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in upvote_civic_issue: {}", msg);
                    return McpToolResult.error("Failed to register upvote: " + msg);
                }
            }
        });
    }

    // 4. get_my_reported_issues
    private void registerGetMyReportedIssues() {
        McpTool tool = McpTool.builder("get_my_reported_issues")
                .description("Retrieves all historical complaints filed by the authenticated resident.")
                .addProperty("authToken", "string", "JWT Bearer token of the citizen", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    String token = requireUserToken(args);
                    List<Map<String, Object>> reports = backendClient.getMyReports(token);
                    return McpToolResult.json(reports, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in get_my_reported_issues: {}", msg);
                    return McpToolResult.error("Failed to fetch reports: " + msg);
                }
            }
        });
    }
}
