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
public class ExecutiveAdminTools {

    private static final Logger log = LoggerFactory.getLogger(ExecutiveAdminTools.class);

    private static final Set<String> ADMIN_ROLES = Set.of("ROLE_ADMIN");

    private final ToolRegistry toolRegistry;
    private final BackendRestClient backendClient;
    private final ObjectMapper objectMapper;
    private final McpJwtVerifier jwtVerifier;

    @Autowired
    public ExecutiveAdminTools(ToolRegistry toolRegistry, BackendRestClient backendClient,
                               ObjectMapper objectMapper, McpJwtVerifier jwtVerifier) {
        this.toolRegistry = toolRegistry;
        this.backendClient = backendClient;
        this.objectMapper = objectMapper;
        this.jwtVerifier = jwtVerifier;
    }

    public ExecutiveAdminTools(ToolRegistry toolRegistry, BackendRestClient backendClient, ObjectMapper objectMapper) {
        this(toolRegistry, backendClient, objectMapper, null);
    }

    private String requireAdminToken(Map<String, Object> args) {
        Object tokenObj = args.get("authToken");
        String token = tokenObj instanceof String s ? s : null;
        if (token == null || token.isBlank()) {
            throw new SecurityException("Admin JWT authToken is required");
        }
        if (jwtVerifier != null) {
            jwtVerifier.requireValidToken(token, ADMIN_ROLES);
        }
        return token;
    }

    @PostConstruct
    public void registerTools() {
        registerGetCityAnalytics();
        registerGetUnassignedTriage();
        registerGetOverdueSlaBreaches();
        registerAssignTicket();
        registerGetStaffDirectory();
        registerGetOpenIssues();
    }

    // 1. get_city_analytics
    private void registerGetCityAnalytics() {
        McpTool tool = McpTool.builder("get_city_analytics")
                .description("Retrieves citywide executive analytics: complaint counts, active/resolved breakdown, department SLA metrics, and top issue categories.")
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in administrator", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    String token = requireAdminToken(args);
                    Map<String, Object> analytics = backendClient.getDashboardAnalytics(token);
                    return McpToolResult.json(analytics, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in get_city_analytics: {}", msg);
                    return McpToolResult.error("Failed to fetch analytics: " + msg);
                }
            }
        });
    }

    // 2. get_unassigned_triage
    private void registerGetUnassignedTriage() {
        McpTool tool = McpTool.builder("get_unassigned_triage")
                .description("Retrieves unassigned civic complaints waiting in the citywide triage queue for officer assignment.")
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in administrator", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    String token = requireAdminToken(args);
                    List<Map<String, Object>> unresolved = backendClient.getUnresolvedIssues(token);
                    List<Map<String, Object>> unassigned = unresolved.stream()
                            .filter(i -> i.get("assignedStaffId") == null && i.get("assignedStaffName") == null)
                            .toList();
                    return McpToolResult.json(unassigned, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in get_unassigned_triage: {}", msg);
                    return McpToolResult.error("Failed to fetch triage backlog: " + msg);
                }
            }
        });
    }

    // 3. get_overdue_sla_breaches
    private void registerGetOverdueSlaBreaches() {
        McpTool tool = McpTool.builder("get_overdue_sla_breaches")
                .description("Audits all unresolved complaints citywide that have breached Citizen Charter SLA deadlines.")
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in administrator", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    String token = requireAdminToken(args);
                    List<Map<String, Object>> unresolved = backendClient.getUnresolvedIssues(token);
                    List<Map<String, Object>> overdue = unresolved.stream()
                            .filter(i -> Boolean.TRUE.equals(i.get("isOverdue")))
                            .toList();
                    return McpToolResult.json(overdue, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in get_overdue_sla_breaches: {}", msg);
                    return McpToolResult.error("Failed to audit SLA breaches: " + msg);
                }
            }
        });
    }

    // 4. assign_ticket (initial assignment for unassigned tickets only; reassignment disabled)
    private void registerAssignTicket() {
        McpTool tool = McpTool.builder("assign_ticket")
                .description("Assigns an unassigned civic ticket to a specific municipal department or field officer. Reassigning already-assigned tickets is not permitted.")
                .addProperty("issueId", "integer", "Unique ID of the unassigned issue to dispatch", true)
                .addProperty("departmentId", "integer", "Target department ID", true)
                .addProperty("staffId", "integer", "Optional target officer ID", false)
                .addProperty("notes", "string", "Operational dispatch or assignment notes", false)
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in administrator", true)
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
                    Long issueId = Long.valueOf(String.valueOf(idObj));

                    Object deptObj = args.get("departmentId");
                    if (deptObj == null) return McpToolResult.error("Parameter 'departmentId' is required");
                    Long departmentId = Long.valueOf(String.valueOf(deptObj));

                    Long staffId = args.get("staffId") != null ? Long.valueOf(String.valueOf(args.get("staffId"))) : null;
                    String notes = args.get("notes") != null ? String.valueOf(args.get("notes")) : "Assigned via MCP Server";
                    String token = requireAdminToken(args);

                    Map<String, Object> result = backendClient.assignIssue(issueId, departmentId, staffId, notes, token);
                    return McpToolResult.json(result, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in assign_ticket: {}", msg);
                    return McpToolResult.error("Failed to assign ticket: " + msg);
                }
            }
        });
    }

    // 5. get_staff_directory
    private void registerGetStaffDirectory() {
        McpTool tool = McpTool.builder("get_staff_directory")
                .description("Retrieves the roster of all municipal field officers, technician IDs, emails, and department affiliations.")
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in administrator", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    String token = requireAdminToken(args);
                    List<Map<String, Object>> users = backendClient.getAdminUsers(token);
                    List<Map<String, Object>> staffList = users.stream()
                            .filter(u -> "ROLE_STAFF".equalsIgnoreCase(String.valueOf(u.get("role"))))
                            .toList();
                    return McpToolResult.json(staffList, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in get_staff_directory: {}", msg);
                    return McpToolResult.error("Failed to fetch staff directory: " + msg);
                }
            }
        });
    }

    // 6. get_open_issues
    private void registerGetOpenIssues() {
        McpTool tool = McpTool.builder("get_open_issues")
                .description("Retrieves all unresolved complaints across all municipal departments in Bengaluru.")
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in administrator", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    String token = requireAdminToken(args);
                    List<Map<String, Object>> unresolved = backendClient.getUnresolvedIssues(token);
                    return McpToolResult.json(unresolved, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in get_open_issues: {}", msg);
                    return McpToolResult.error("Failed to fetch open issues: " + msg);
                }
            }
        });
    }
}
