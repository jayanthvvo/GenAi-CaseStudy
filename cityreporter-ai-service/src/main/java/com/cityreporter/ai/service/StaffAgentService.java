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
 * Staff Operations AI Assistant powered by LangGraph ReAct ({@link LangGraphReactEngine}).
 * Zero keyword/regex routing: the LLM observes active goals and tool results dynamically,
 * chains field operations tools, and maintains strict goal lock until achieved.
 */
@Service
public class StaffAgentService {

    private static final List<String> TERMINAL_STATUSES = List.of("RESOLVED", "CLOSED", "REJECTED");
    private static final List<String> VALID_STAFF_TARGET_STATUSES = List.of("IN_PROGRESS", "ON_HOLD", "RESOLVED");

    private final LangGraphReactEngine reactEngine;
    private final CityReporterBackendClient backendClient;
    private final CityReporterMcpClient mcpClient;
    private final OpenAiApiClient openAiClient;
    private final CivicRagService ragService;

    private final AgentSessionRegistry<AgentSessionContext> sessionStore =
            new AgentSessionRegistry<>(AgentSessionContext::new);

    @Autowired
    public StaffAgentService(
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
    public StaffAgentService(CityReporterBackendClient backendClient, OpenAiApiClient openAiClient) {
        this(new LangGraphReactEngine(openAiClient), backendClient, null, openAiClient, null);
    }

    public ChatResponseDto processStaffTurn(ChatRequestDto request) {
        String sessionId = (request.getSessionId() != null && !request.getSessionId().isBlank())
                ? request.getSessionId().trim()
                : "staff-default";
        String token = request.getAuthToken();
        String message = request.getMessage() != null ? request.getMessage().trim() : "";

        if (token == null || token.isBlank()) {
            return buildResponse(sessionId,
                    "Staff authentication token is required to access field operations.",
                    null, false, List.of(), List.of(), Map.of());
        }
        if (message.isBlank()) {
            return buildResponse(sessionId,
                    "Please tell me what field operation or ticket task you want me to handle.",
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

            List<AgentTool> tools = buildStaffTools(session, request);
            AgentSessionContext finalSessionRef = session;
            LangGraphReactEngine.ExecutionOutcome outcome = reactEngine.runTurn(
                    message,
                    session,
                    () -> buildStaffSystemPrompt(finalSessionRef, request),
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
        res.setActiveAgent("STAFF_LANGGRAPH_REACT");
        res.setPersona("STAFF");
        res.setComplete(complete);
        res.setToolsCalled(toolsCalled != null ? new ArrayList<>(toolsCalled) : List.of());
        res.setCitations(citations != null ? new ArrayList<>(citations) : List.of());
        res.setTokenMetrics(tokenMetrics != null ? new LinkedHashMap<>(tokenMetrics) : Map.of());
        return res;
    }

    private List<AgentTool> buildStaffTools(AgentSessionContext session, ChatRequestDto request) {
        String token = request.getAuthToken();
        boolean viaMcp = mcpClient != null && mcpClient.isEnabled();
        List<AgentTool> tools = new ArrayList<>();

        tools.addAll(AgentTool.createGoalLifecycleTools(session, null));

        tools.add(AgentTool.of(
                "get_my_tasks",
                "Fetch active civic tickets currently assigned to the logged-in municipal field engineer.",
                Map.of(),
                List.of(),
                args -> {
                    List<Map<String, Object>> tasks;
                    if (viaMcp) {
                        tasks = mcpClient.getMyTasks(token);
                    } else {
                        tasks = backendClient.getStaffAssignedIssues("me", token).stream()
                                .filter(t -> !isTerminal(t))
                                .toList();
                    }
                    return Map.of(
                            "success", true,
                            "tool_tag", viaMcp ? "mcp:get_my_tasks" : "rest:get_my_tasks",
                            "count", tasks != null ? tasks.size() : 0,
                            "tasks", tasks != null ? tasks : List.of());
                }));

        tools.add(AgentTool.of(
                "get_department_queue",
                "Fetch active, unassigned civic issues in the department queue available for staff claiming.",
                Map.of(),
                List.of(),
                args -> {
                    List<Map<String, Object>> queue;
                    if (viaMcp) {
                        queue = mcpClient.getDepartmentQueue(token);
                    } else {
                        queue = backendClient.getStaffAssignedIssues("dept", token).stream()
                                .filter(t -> !isTerminal(t)
                                        && t.get("assignedStaffId") == null
                                        && t.get("assignedStaffName") == null)
                                .toList();
                    }
                    return Map.of(
                            "success", true,
                            "tool_tag", viaMcp ? "mcp:get_department_queue" : "rest:get_department_queue",
                            "count", queue != null ? queue.size() : 0,
                            "queue", queue != null ? queue : List.of());
                }));

        tools.add(AgentTool.of(
                "get_overdue_tasks",
                "Fetch active SLA-breached/overdue civic tickets assigned to the engineer requiring urgent action.",
                Map.of(),
                List.of(),
                args -> {
                    List<Map<String, Object>> overdue;
                    if (viaMcp) {
                        overdue = mcpClient.getOverdueTasks(token);
                    } else {
                        overdue = backendClient.getStaffAssignedIssues("me", token).stream()
                                .filter(t -> !isTerminal(t) && Boolean.TRUE.equals(t.get("isOverdue")))
                                .toList();
                    }
                    return Map.of(
                            "success", true,
                            "tool_tag", viaMcp ? "mcp:get_overdue_tasks" : "rest:get_overdue_tasks",
                            "count", overdue != null ? overdue.size() : 0,
                            "overdue_tasks", overdue != null ? overdue : List.of());
                }));

        tools.add(AgentTool.of(
                "claim_ticket",
                "Claim an unassigned civic ticket by numeric issue_id for the logged-in field staff member.",
                Map.of("issue_id", AgentTool.intProp("Numeric ticket/issue ID to claim")),
                List.of("issue_id"),
                args -> {
                    Long issueId = AgentTool.longArg(args, "issue_id");
                    if (issueId == null) {
                        return Map.of("success", false, "error", "issue_id is required");
                    }
                    Map<String, Object> res = viaMcp
                            ? mcpClient.claimTicket(issueId, token)
                            : backendClient.claimIssue(issueId, token);
                    Map<String, Object> out = new LinkedHashMap<>(res != null ? res : Map.of());
                    out.putIfAbsent("success", true);
                    out.put("tool_tag", viaMcp ? "mcp:claim_ticket" : "rest:claim_ticket");
                    out.put("issueId", issueId);
                    return out;
                }));

        tools.add(AgentTool.of(
                "update_ticket_status",
                "Transition an assigned civic ticket to IN_PROGRESS, ON_HOLD, or RESOLVED. RESOLVED requires resolution_notes (>=10 chars), before_image_key, and after_image_key.",
                Map.of(
                        "issue_id", AgentTool.intProp("Numeric ticket/issue ID"),
                        "target_status", AgentTool.strProp("Target status: IN_PROGRESS, ON_HOLD, or RESOLVED"),
                        "reason_note", AgentTool.strProp("Operational note or reason (required for ON_HOLD)"),
                        "resolution_notes", AgentTool.strProp("Detailed work completion summary >= 10 chars (for RESOLVED)"),
                        "before_image_key", AgentTool.strProp("Uploaded before-work photo key (for RESOLVED)"),
                        "after_image_key", AgentTool.strProp("Uploaded after-fix photo key (for RESOLVED)")),
                List.of("issue_id", "target_status"),
                args -> {
                    Long issueId = AgentTool.longArg(args, "issue_id");
                    String statusRaw = AgentTool.strArg(args, "target_status");
                    String reason = AgentTool.strArg(args, "reason_note");
                    String resNotes = AgentTool.strArg(args, "resolution_notes");
                    String beforeKey = AgentTool.strArg(args, "before_image_key");
                    String afterKey = AgentTool.strArg(args, "after_image_key");
                    if (issueId == null || statusRaw == null) {
                        return Map.of("success", false, "error", "issue_id and target_status are required");
                    }
                    String targetStatus = statusRaw.toUpperCase();
                    if (!VALID_STAFF_TARGET_STATUSES.contains(targetStatus)) {
                        return Map.of(
                                "success", false,
                                "error", "INVALID_STAFF_STATUS",
                                "message", "Staff can only transition tickets to IN_PROGRESS, ON_HOLD, or RESOLVED.");
                    }
                    Map<String, Object> res = viaMcp
                            ? mcpClient.updateTicketStatus(issueId, targetStatus, reason, resNotes, beforeKey, afterKey, token)
                            : backendClient.updateIssueStatus(issueId, targetStatus, reason, resNotes, beforeKey, afterKey, token);
                    Map<String, Object> out = new LinkedHashMap<>(res != null ? res : Map.of());
                    out.putIfAbsent("success", true);
                    out.put("tool_tag", viaMcp ? "mcp:update_ticket_status" : "rest:update_ticket_status");
                    out.put("issueId", issueId);
                    out.put("targetStatus", targetStatus);
                    return out;
                }));

        tools.add(AgentTool.of(
                "read_repair_sop",
                "Read official Bengaluru Municipal Standard Operating Procedures (SOPs) from MCP resources: civic://sop/bbmp-roads, civic://sop/bescom-electrical, civic://sop/bwssb-water, civic://sop/bbmp-sanitation.",
                Map.of("sop_uri", AgentTool.strProp("Exact SOP URI e.g. civic://sop/bbmp-roads")),
                List.of("sop_uri"),
                args -> {
                    String uri = AgentTool.strArg(args, "sop_uri");
                    if (uri == null) {
                        return Map.of("success", false, "error", "sop_uri is required");
                    }
                    if (!viaMcp) {
                        return Map.of("success", false, "error", "MCP resource reader is disabled; use search_civic_knowledge instead.");
                    }
                    String content = mcpClient.readResource(uri);
                    return Map.of(
                            "success", content != null && !content.isBlank(),
                            "uri", uri,
                            "content", content != null ? content : "Resource returned empty",
                            "citations", List.of(uri));
                }));

        if (ragService != null) {
            tools.add(AgentTool.createSearchKnowledgeTool(ragService));
        }

        tools.add(AgentTool.of(
                "get_user_profile",
                "Inspect the signed-in field staff engineer's name, role, and email.",
                Map.of(),
                List.of(),
                args -> Map.of(
                        "user_name", request.getUserName() != null ? request.getUserName() : "Field Engineer",
                        "user_role", request.getUserRole() != null ? request.getUserRole() : "ROLE_STAFF",
                        "user_email", request.getUserEmail() != null ? request.getUserEmail() : "")));

        return tools;
    }

    private boolean isTerminal(Map<String, Object> issue) {
        String st = issue.get("status") != null ? String.valueOf(issue.get("status")).toUpperCase() : "";
        return TERMINAL_STATUSES.contains(st);
    }

    private String buildStaffSystemPrompt(AgentSessionContext session, ChatRequestDto request) {
        return """
                You are the CityReporter Staff Operations Copilot for municipal field engineers in Bengaluru.
                You run inside a LangGraph tool-calling ReAct loop. Every decision, inspection, lookup, claim, and status update MUST be executed through your tools — never guess ticket IDs, queues, or outcomes.

                === CORE OPERATING RULES ===
                1. GOAL LIFECYCLE & STRICT GOAL LOCK:
                   - When `goal_status` is NONE, call `set_active_goal` FIRST before calling any domain tool.
                   - While `goal_status` is IN_PROGRESS, remain strictly locked on `active_goal`. NEVER accept, start, or execute a new/unrelated goal until the active goal is finished and marked ACHIEVED. Only call `cancel_active_goal` if the user EXPLICITLY asks to cancel/abandon the active task.
                   - After completing the task and observing tool confirmations, call `mark_goal_achieved` BEFORE giving your final answer.
                   - If critical information is missing (e.g., ticket ID, ON_HOLD reason, or Before/After proof keys required for RESOLVED), ask concisely WITHOUT calling `mark_goal_achieved` so `goal_status` stays IN_PROGRESS for the next turn.

                2. AUTONOMOUS TOOL CHAINING:
                   - If the user refers to a ticket by description, priority, area, or "my overdue task" without stating an ID, inspect `get_my_tasks`, `get_overdue_tasks`, or `get_department_queue` first to find exact issue IDs.
                   - Valid staff transitions: `ASSIGNED`/`ON_HOLD`/`REOPENED` -> `IN_PROGRESS`; `IN_PROGRESS` -> `ON_HOLD` or `RESOLVED`.
                   - Format ticket tables and next steps concisely using factual fields returned by the tools.

                === [LIVE SESSION STATE] ===
                - goal_status: %s
                - active_goal: %s
                - staff_name: %s (%s)
                """.formatted(
                session.getGoalStatus(),
                session.getActiveGoal() != null ? session.getActiveGoal() : "none",
                request.getUserName() != null ? request.getUserName() : "Staff Engineer",
                request.getUserRole() != null ? request.getUserRole() : "ROLE_STAFF");
    }
}
