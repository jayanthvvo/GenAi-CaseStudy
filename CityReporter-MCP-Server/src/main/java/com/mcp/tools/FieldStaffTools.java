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
public class FieldStaffTools {

    private static final Logger log = LoggerFactory.getLogger(FieldStaffTools.class);

    private static final Set<String> STAFF_ROLES = Set.of("ROLE_STAFF", "ROLE_ADMIN");

    private final ToolRegistry toolRegistry;
    private final BackendRestClient backendClient;
    private final ObjectMapper objectMapper;
    private final McpJwtVerifier jwtVerifier;

    @Autowired
    public FieldStaffTools(ToolRegistry toolRegistry, BackendRestClient backendClient,
                           ObjectMapper objectMapper, McpJwtVerifier jwtVerifier) {
        this.toolRegistry = toolRegistry;
        this.backendClient = backendClient;
        this.objectMapper = objectMapper;
        this.jwtVerifier = jwtVerifier;
    }

    public FieldStaffTools(ToolRegistry toolRegistry, BackendRestClient backendClient, ObjectMapper objectMapper) {
        this(toolRegistry, backendClient, objectMapper, null);
    }

    private String requireStaffToken(Map<String, Object> args) {
        Object tokenObj = args.get("authToken");
        String token = tokenObj instanceof String s ? s : null;
        if (token == null || token.isBlank()) {
            throw new SecurityException("Staff JWT authToken is required");
        }
        if (jwtVerifier != null) {
            jwtVerifier.requireValidToken(token, STAFF_ROLES);
        }
        return token;
    }

    @PostConstruct
    public void registerTools() {
        registerClaimTicket();
        registerUpdateTicketStatus();
        registerGetDepartmentQueue();
        registerGetMyTasks();
        registerGetOverdueTasks();
    }

    // 1. claim_ticket
    private void registerClaimTicket() {
        McpTool tool = McpTool.builder("claim_ticket")
                .description("Claims an unassigned municipal ticket for the authenticated field technician so work can begin.")
                .addProperty("issueId", "integer", "Unique numeric ID of the ticket to claim", true)
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in staff member", true)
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
                    if (idObj == null) {
                        return McpToolResult.error("Parameter 'issueId' is required");
                    }
                    Long issueId = Long.valueOf(String.valueOf(idObj));
                    String token = requireStaffToken(args);

                    Map<String, Object> result = backendClient.claimIssue(issueId, token);
                    return McpToolResult.json(result, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in claim_ticket tool: {}", msg);
                    return McpToolResult.error("Unable to claim ticket: " + msg);
                }
            }
        });
    }

    // 2. update_ticket_status
    private void registerUpdateTicketStatus() {
        McpTool tool = McpTool.builder("update_ticket_status")
                .description("Updates the workflow status of an assigned ticket (IN_PROGRESS, ON_HOLD, RESOLVED).")
                .addProperty("issueId", "integer", "Unique numeric ID of the ticket", true)
                .addProperty("targetStatus", "string", "Target status: IN_PROGRESS, ON_HOLD, or RESOLVED", true)
                .addProperty("reasonNote", "string", "Operational note or reason (required for ON_HOLD)", false)
                .addProperty("resolutionNotes", "string", "Detailed resolution summary >= 10 chars (required for RESOLVED)", false)
                .addProperty("beforeImageKey", "string", "Uploaded before-work photo key (required for RESOLVED)", false)
                .addProperty("afterImageKey", "string", "Uploaded after-fix photo key (required for RESOLVED)", false)
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in staff member", true)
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

                    Object targetObj = args.get("targetStatus");
                    String targetStatus = targetObj != null ? String.valueOf(targetObj).trim().toUpperCase() : "";
                    if (targetStatus.isBlank()) {
                        return McpToolResult.error("Parameter 'targetStatus' is required");
                    }

                    String note = args.get("reasonNote") != null ? String.valueOf(args.get("reasonNote")) : null;
                    String resNotes = args.get("resolutionNotes") != null ? String.valueOf(args.get("resolutionNotes")) : null;
                    String beforeKey = args.get("beforeImageKey") != null ? String.valueOf(args.get("beforeImageKey")) : null;
                    String afterKey = args.get("afterImageKey") != null ? String.valueOf(args.get("afterImageKey")) : null;
                    String token = requireStaffToken(args);

                    Map<String, Object> result = backendClient.updateIssueStatus(
                            issueId, targetStatus, note, resNotes, beforeKey, afterKey, token);
                    return McpToolResult.json(result, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in update_ticket_status tool: {}", msg);
                    return McpToolResult.error("Status update denied: " + msg);
                }
            }
        });
    }

    // 3. get_department_queue
    private void registerGetDepartmentQueue() {
        McpTool tool = McpTool.builder("get_department_queue")
                .description("Retrieves active, unassigned civic tickets pending in the technician's department work queue.")
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in staff member", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    String token = requireStaffToken(args);
                    List<Map<String, Object>> list = backendClient.getStaffAssignedIssues("dept", token).stream()
                            .filter(i -> {
                                String st = String.valueOf(i.get("status"));
                                boolean active = !"CLOSED".equalsIgnoreCase(st)
                                        && !"RESOLVED".equalsIgnoreCase(st)
                                        && !"REJECTED".equalsIgnoreCase(st);
                                boolean unassigned = i.get("assignedStaffId") == null && i.get("assignedStaffName") == null;
                                return active && unassigned;
                            })
                            .toList();
                    return McpToolResult.json(list, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in get_department_queue: {}", msg);
                    return McpToolResult.error("Failed to fetch department queue: " + msg);
                }
            }
        });
    }

    // 4. get_my_tasks
    private void registerGetMyTasks() {
        McpTool tool = McpTool.builder("get_my_tasks")
                .description("Retrieves all active civic tickets currently assigned to the authenticated field technician.")
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in staff member", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    String token = requireStaffToken(args);
                    List<Map<String, Object>> list = backendClient.getStaffAssignedIssues("me", token).stream()
                            .filter(i -> {
                                String st = String.valueOf(i.get("status"));
                                return !"CLOSED".equalsIgnoreCase(st) && !"RESOLVED".equalsIgnoreCase(st) && !"REJECTED".equalsIgnoreCase(st);
                            })
                            .toList();
                    return McpToolResult.json(list, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in get_my_tasks: {}", msg);
                    return McpToolResult.error("Failed to fetch assigned tasks: " + msg);
                }
            }
        });
    }

    // 5. get_overdue_tasks
    private void registerGetOverdueTasks() {
        McpTool tool = McpTool.builder("get_overdue_tasks")
                .description("Audits and returns overdue active tickets assigned to the authenticated technician.")
                .addProperty("authToken", "string", "JWT Bearer token of the logged-in staff member", true)
                .build();

        toolRegistry.registerTool(new McpToolHandler() {
            @Override
            public McpTool getDefinition() {
                return tool;
            }

            @Override
            public McpToolResult execute(Map<String, Object> args) {
                try {
                    String token = requireStaffToken(args);
                    List<Map<String, Object>> overdue = backendClient.getStaffAssignedIssues("me", token).stream()
                            .filter(i -> Boolean.TRUE.equals(i.get("isOverdue")))
                            .filter(i -> {
                                String st = String.valueOf(i.get("status"));
                                return !"CLOSED".equalsIgnoreCase(st) && !"RESOLVED".equalsIgnoreCase(st) && !"REJECTED".equalsIgnoreCase(st);
                            })
                            .toList();
                    return McpToolResult.json(overdue, objectMapper);
                } catch (Exception e) {
                    String msg = backendClient.extractErrorMessage(e);
                    log.warn("Error in get_overdue_tasks: {}", msg);
                    return McpToolResult.error("Failed to audit overdue tasks: " + msg);
                }
            }
        });
    }
}
