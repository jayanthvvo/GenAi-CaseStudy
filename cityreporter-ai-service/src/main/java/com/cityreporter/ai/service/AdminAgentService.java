package com.cityreporter.ai.service;

import com.cityreporter.ai.agent.AgentSessionContext;
import com.cityreporter.ai.agent.AgentSessionRegistry;
import com.cityreporter.ai.agent.AgentTool;
import com.cityreporter.ai.agent.GoalStatus;
import com.cityreporter.ai.agent.LangGraphReactEngine;
import com.cityreporter.ai.client.CityReporterBackendClient;
import com.cityreporter.ai.client.CityReporterMcpClient;
import com.cityreporter.ai.client.OpenAiApiClient;
import com.cityreporter.ai.dto.ChatRequestDto;
import com.cityreporter.ai.dto.ChatResponseDto;
import com.cityreporter.ai.rag.CivicRagService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Executive Admin AI Copilot powered by LangGraph ReAct ({@link LangGraphReactEngine}).
 * Zero keyword/regex routing: all analytics queries, triage lookups, staff matching,
 * initial ticket assignments, and strict goal locks execute autonomously via LLM + tools.
 */
@Service
public class AdminAgentService {

    private static final List<String> VALID_ISSUE_STATUSES = List.of(
            "REPORTED", "UNDER_REVIEW", "ASSIGNED", "IN_PROGRESS",
            "ON_HOLD", "RESOLVED", "CLOSED", "REJECTED");

    private final LangGraphReactEngine reactEngine;
    private final CityReporterBackendClient backendClient;
    private final CityReporterMcpClient mcpClient;
    private final OpenAiApiClient openAiClient;
    private final CivicRagService ragService;

    private final AgentSessionRegistry<AgentSessionContext> sessionStore =
            new AgentSessionRegistry<>(AgentSessionContext::new);

    @Autowired
    public AdminAgentService(
            LangGraphReactEngine reactEngine,
            CityReporterBackendClient backendClient,
            CityReporterMcpClient mcpClient,
            OpenAiApiClient openAiClient,
            CivicRagService ragService) {
        this.reactEngine = reactEngine;
        this.backendClient = backendClient;
        this.mcpClient = mcpClient;
        this.openAiClient = openAiClient;
        this.ragService = ragService;
    }

    /**
     * Backwards-compatible constructor used by standalone unit tests.
     */
    public AdminAgentService(CityReporterBackendClient backendClient, OpenAiApiClient openAiClient) {
        this(new LangGraphReactEngine(openAiClient), backendClient, null, openAiClient, null);
    }

    public ChatResponseDto processAdminTurn(ChatRequestDto request) {
        String sessionId = (request.getSessionId() != null && !request.getSessionId().isBlank())
                ? request.getSessionId().trim()
                : "admin-default";
        String token = request.getAuthToken();
        String message = request.getMessage() != null ? request.getMessage().trim() : "";

        if (token == null || token.isBlank()) {
            return buildResponse(sessionId,
                    "Admin authentication token is required for municipal executive operations.",
                    null, false, List.of(), List.of(), Map.of());
        }
        if (message.isBlank()) {
            return buildResponse(sessionId,
                    "Please specify what municipal oversight, analytics, or ticket assignment goal you need help with.",
                    null, false, List.of(), List.of(), Map.of());
        }

        AgentSessionContext session = sessionStore.getOrCreate(sessionId);

        synchronized (session) {
            if (session.isCleared()) {
                session = sessionStore.getOrCreate(sessionId);
            }
            if (!session.claimOrVerifyOwner(request.getUserId())) {
                return buildResponse(sessionId,
                        "Session ownership mismatch: access denied.",
                        "SESSION_FORBIDDEN", false, List.of(), List.of(), Map.of());
            }
            session.prepareForNewUserTurn();

            List<AgentTool> tools = buildAdminTools(session, request);
            AgentSessionContext finalSessionRef = session;
            LangGraphReactEngine.ExecutionOutcome outcome = reactEngine.runTurn(
                    message,
                    session,
                    () -> buildAdminSystemPrompt(finalSessionRef, request),
                    tools);

            if (!outcome.success()) {
                return buildResponse(sessionId, outcome.reply(), outcome.errorMessage(), false,
                        outcome.toolsCalled(), outcome.toCitationMaps(), outcome.toTokenMetricsMap());
            }

            boolean achieved = session.getGoalStatus() == GoalStatus.ACHIEVED;
            return buildResponse(sessionId, outcome.reply(), null, achieved,
                    outcome.toolsCalled(), outcome.toCitationMaps(), outcome.toTokenMetricsMap());
        }
    }

    public boolean isSessionOwnedBy(String sessionId, Long userId) {
        AgentSessionContext existing = sessionStore.getIfPresent(sessionId);
        return existing == null || existing.getOwnerUserId() == null || existing.getOwnerUserId().equals(userId);
    }

    public boolean claimSessionOwner(String sessionId, Long userId) {
        AgentSessionContext existing = sessionStore.getIfPresent(sessionId);
        return existing == null || existing.claimOrVerifyOwner(userId);
    }

    public void clearSession(String sessionId) {
        sessionStore.clear(sessionId);
    }

    private ChatResponseDto buildResponse(
            String sessionId,
            String replyText,
            String errorMessage,
            boolean complete,
            List<String> toolsCalled,
            List<Map<String, String>> citations,
            Map<String, Integer> tokenMetrics) {
        ChatResponseDto res = new ChatResponseDto();
        res.setSessionId(sessionId);
        res.setReplyText(replyText);
        res.setErrorMessage(errorMessage);
        res.setActiveAgent("ADMIN_LANGGRAPH_REACT");
        res.setPersona("ADMIN");
        res.setComplete(complete);
        res.setToolsCalled(toolsCalled != null ? new ArrayList<>(toolsCalled) : List.of());
        res.setCitations(citations != null ? new ArrayList<>(citations) : List.of());
        res.setTokenMetrics(tokenMetrics != null ? new LinkedHashMap<>(tokenMetrics) : Map.of());
        return res;
    }

    private List<AgentTool> buildAdminTools(AgentSessionContext session, ChatRequestDto request) {
        String token = request.getAuthToken();
        boolean viaMcp = mcpClient != null && mcpClient.isEnabled();
        List<AgentTool> tools = new ArrayList<>();

        tools.addAll(AgentTool.createGoalLifecycleTools(session, null));

        tools.add(AgentTool.of(
                "get_city_analytics",
                "Fetch citywide civic operations KPIs, total open tickets, SLA breach counts, and department/status metrics.",
                Map.of(),
                List.of(),
                args -> {
                    Map<String, Object> analytics = viaMcp
                            ? mcpClient.getCityAnalytics(token)
                            : backendClient.getDashboardAnalytics(token);
                    Map<String, Object> out = new LinkedHashMap<>(analytics != null ? analytics : Map.of());
                    out.put("success", analytics != null && !analytics.isEmpty());
                    out.put("tool_tag", viaMcp ? "mcp:get_city_analytics" : "rest:get_dashboard_analytics");
                    return out;
                }));

        tools.add(AgentTool.of(
                "get_overdue_sla_breaches",
                "Fetch all currently open municipal tickets that have breached their SLA resolution deadline.",
                Map.of(),
                List.of(),
                args -> {
                    List<Map<String, Object>> breaches;
                    if (viaMcp) {
                        breaches = mcpClient.getOverdueSlaBreaches(token);
                    } else {
                        breaches = backendClient.getUnresolvedIssues(token).stream()
                                .filter(t -> Boolean.TRUE.equals(t.get("isOverdue")))
                                .toList();
                    }
                    return Map.of(
                            "success", true,
                            "tool_tag", viaMcp ? "mcp:get_overdue_sla_breaches" : "rest:get_overdue_sla_breaches",
                            "count", breaches != null ? breaches.size() : 0,
                            "breaches", breaches != null ? breaches : List.of());
                }));

        tools.add(AgentTool.of(
                "get_unassigned_triage",
                "Fetch open municipal issues that have not yet been assigned to a staff member.",
                Map.of(),
                List.of(),
                args -> {
                    List<Map<String, Object>> unassigned;
                    if (viaMcp) {
                        unassigned = mcpClient.getUnassignedTriage(token);
                    } else {
                        unassigned = backendClient.getUnresolvedIssues(token).stream()
                                .filter(t -> t.get("assignedStaffId") == null
                                        && (t.get("assignedStaffName") == null
                                                || String.valueOf(t.get("assignedStaffName")).isBlank()))
                                .toList();
                    }
                    return Map.of(
                            "success", true,
                            "tool_tag", viaMcp ? "mcp:get_unassigned_triage" : "rest:get_unassigned_triage",
                            "count", unassigned != null ? unassigned.size() : 0,
                            "unassigned_issues", unassigned != null ? unassigned : List.of());
                }));

        tools.add(AgentTool.of(
                "get_open_issues",
                "Fetch all open/unresolved civic tickets across the municipality.",
                Map.of(),
                List.of(),
                args -> {
                    List<Map<String, Object>> open = viaMcp
                            ? mcpClient.getOpenIssues(token)
                            : backendClient.getUnresolvedIssues(token);
                    return Map.of(
                            "success", true,
                            "tool_tag", viaMcp ? "mcp:get_open_issues" : "rest:get_unresolved_issues",
                            "count", open != null ? open.size() : 0,
                            "open_issues", open != null ? open : List.of());
                }));

        tools.add(AgentTool.of(
                "get_issues_by_status",
                "Fetch civic tickets filtered by exact status: REPORTED, UNDER_REVIEW, ASSIGNED, IN_PROGRESS, ON_HOLD, RESOLVED, CLOSED, or REJECTED.",
                Map.of("status", AgentTool.strProp("Exact ticket status (REPORTED, UNDER_REVIEW, ASSIGNED, IN_PROGRESS, ON_HOLD, RESOLVED, CLOSED, REJECTED)")),
                List.of("status"),
                args -> {
                    String statusRaw = AgentTool.strArg(args, "status");
                    if (statusRaw == null) {
                        return Map.of("success", false, "error", "status is required");
                    }
                    String normalized = statusRaw.toUpperCase();
                    if (!VALID_ISSUE_STATUSES.contains(normalized)) {
                        return Map.of(
                                "success", false,
                                "error", "INVALID_STATUS",
                                "valid_statuses", VALID_ISSUE_STATUSES,
                                "message", "Invalid status '" + normalized + "'. Use one of: " + String.join(", ", VALID_ISSUE_STATUSES));
                    }
                    List<Map<String, Object>> list = backendClient.getIssuesByStatus(normalized, token);
                    return Map.of(
                            "success", true,
                            "tool_tag", "rest:get_issues_by_status",
                            "status", normalized,
                            "count", list != null ? list.size() : 0,
                            "issues", list != null ? list : List.of());
                }));

        tools.add(AgentTool.of(
                "get_staff_directory",
                "Fetch the roster of all active municipal field staff engineers with their IDs, names, emails, and departments.",
                Map.of(),
                List.of(),
                args -> {
                    List<Map<String, Object>> staff;
                    if (viaMcp) {
                        staff = mcpClient.getStaffDirectory(token);
                    } else {
                        staff = backendClient.getAdminUsers(token).stream()
                                .filter(u -> "ROLE_STAFF".equalsIgnoreCase(String.valueOf(u.get("role"))))
                                .toList();
                    }
                    return Map.of(
                            "success", true,
                            "tool_tag", viaMcp ? "mcp:get_staff_directory" : "rest:get_staff_directory",
                            "count", staff != null ? staff.size() : 0,
                            "staff", staff != null ? staff : List.of());
                }));

        tools.add(AgentTool.of(
                "get_departments",
                "Fetch all municipal departments (ID, code, name) available for ticket assignment.",
                Map.of(),
                List.of(),
                args -> {
                    List<Map<String, Object>> depts = backendClient.getDepartments();
                    return Map.of(
                            "success", true,
                            "tool_tag", "rest:get_departments",
                            "count", depts != null ? depts.size() : 0,
                            "departments", depts != null ? depts : List.of());
                }));

        tools.add(AgentTool.of(
                "assign_ticket",
                "Assign an unassigned civic ticket by issue_id to a target department_id and optional staff_id. Already-assigned tickets cannot be reassigned. Call get_staff_directory and get_departments first to resolve exact department_id and staff_id.",
                Map.of(
                        "issue_id", AgentTool.intProp("Numeric ticket/issue ID"),
                        "department_id", AgentTool.intProp("Target municipal department ID (required)"),
                        "staff_id", AgentTool.intProp("Optional target field staff user ID"),
                        "notes", AgentTool.strProp("Optional executive directive or assignment notes")),
                List.of("issue_id", "department_id"),
                args -> {
                    Long issueId = AgentTool.longArg(args, "issue_id");
                    Long deptId = AgentTool.longArg(args, "department_id");
                    Long staffId = AgentTool.longArg(args, "staff_id");
                    String notes = AgentTool.strArg(args, "notes");
                    if (issueId == null || deptId == null) {
                        return Map.of(
                                "success", false,
                                "error", "MISSING_PARAMS",
                                "message", "Both issue_id and department_id are required to assign a ticket.");
                    }
                    String directive = notes != null ? notes : "Assigned via Admin Copilot";
                    try {
                        Map<String, Object> res = viaMcp
                                ? mcpClient.assignTicket(issueId, deptId, staffId, directive, token)
                                : backendClient.assignIssue(issueId, deptId, staffId, directive, token);
                        Map<String, Object> out = new LinkedHashMap<>(res != null ? res : Map.of());
                        out.putIfAbsent("success", true);
                        out.put("tool_tag", viaMcp ? "mcp:assign_ticket" : "rest:assign_issue");
                        out.put("issueId", issueId);
                        return out;
                    } catch (Exception e) {
                        return Map.of(
                                "success", false,
                                "error", "ASSIGNMENT_DENIED",
                                "message", e.getMessage() != null ? e.getMessage() : "Ticket assignment failed.");
                    }
                }));

        if (ragService != null) {
            tools.add(AgentTool.createSearchKnowledgeTool(ragService));
        }

        tools.add(AgentTool.of(
                "get_user_profile",
                "Inspect the signed-in executive admin's name, role, and email.",
                Map.of(),
                List.of(),
                args -> Map.of(
                        "user_name", request.getUserName() != null ? request.getUserName() : "Municipal Admin",
                        "user_role", request.getUserRole() != null ? request.getUserRole() : "ROLE_ADMIN",
                        "user_email", request.getUserEmail() != null ? request.getUserEmail() : "")));

        return tools;
    }

    private String buildAdminSystemPrompt(AgentSessionContext session, ChatRequestDto request) {
        return """
                You are the CityReporter Executive Admin Copilot for Bengaluru municipal command & operations.
                You run inside a LangGraph tool-calling ReAct loop. Every analytics query, triage review, staff lookup, and initial ticket assignment MUST be executed through your tools — never fabricate numbers, IDs, or names.

                === CORE OPERATING RULES ===
                1. GOAL LIFECYCLE & STRICT GOAL LOCK:
                   - When `goal_status` is NONE, call `set_active_goal` FIRST before calling any domain tool.
                   - While `goal_status` is IN_PROGRESS, remain strictly locked on `active_goal`. NEVER accept, start, or execute a new/unrelated goal until the active goal is finished and marked ACHIEVED. Only call `cancel_active_goal` if the admin EXPLICITLY asks to cancel/abandon the current task.
                   - After completing the goal and verifying tool outputs, call `mark_goal_achieved` BEFORE returning your final answer.
                   - If clarification is required (for example, multiple staff members match a name, or issue ID is ambiguous), ask clearly WITHOUT calling `mark_goal_achieved` so `goal_status` stays IN_PROGRESS for the next turn.

                2. AUTONOMOUS TOOL CHAINING:
                   - When assigning an unassigned ticket by staff name or department name, ALWAYS call `get_staff_directory` and/or `get_departments` first to resolve exact numeric `department_id` and `staff_id` before calling `assign_ticket`. Already-assigned tickets cannot be reassigned.
                   - When triaging bottlenecks or breaches, call `get_city_analytics`, `get_overdue_sla_breaches`, and/or `get_unassigned_triage` as needed and synthesize an accurate executive briefing.

                === [LIVE SESSION STATE] ===
                - goal_status: %s
                - active_goal: %s
                - admin_name: %s (%s)
                """.formatted(
                session.getGoalStatus(),
                session.getActiveGoal() != null ? session.getActiveGoal() : "none",
                request.getUserName() != null ? request.getUserName() : "Municipal Admin",
                request.getUserRole() != null ? request.getUserRole() : "ROLE_ADMIN");
    }
}
