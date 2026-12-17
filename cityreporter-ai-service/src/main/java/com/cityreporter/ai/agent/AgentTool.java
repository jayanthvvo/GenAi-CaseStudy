package com.cityreporter.ai.agent;

import com.cityreporter.ai.rag.CivicRagService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import org.springframework.ai.document.Document;

/**
 * Definition and executor for a single OpenAI function-calling tool inside LangGraph.
 */
public record AgentTool(
        String name,
        Map<String, Object> declaration,
        Function<Map<String, Object>, Map<String, Object>> handler) {

    public static AgentTool of(
            String name,
            String description,
            Map<String, Object> properties,
            List<String> required,
            Function<Map<String, Object>, Map<String, Object>> handler) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties != null ? properties : Map.of());
        if (required != null && !required.isEmpty()) {
            schema.put("required", required);
        }
        Map<String, Object> decl = new LinkedHashMap<>();
        decl.put("name", name);
        decl.put("description", description);
        decl.put("parameters", schema);
        return new AgentTool(name, decl, handler);
    }

    public Map<String, Object> execute(Map<String, Object> args) {
        return handler.apply(args != null ? args : Map.of());
    }

    // --- OpenAI JSON Schema Parameter Helpers ---

    public static Map<String, Object> strProp(String description) {
        return Map.of("type", "string", "description", description);
    }

    public static Map<String, Object> intProp(String description) {
        return Map.of("type", "integer", "description", description);
    }

    public static Map<String, Object> numProp(String description) {
        return Map.of("type", "number", "description", description);
    }

    public static Map<String, Object> boolProp(String description) {
        return Map.of("type", "boolean", "description", description);
    }

    // --- Safe Argument Extraction Helpers ---

    public static String strArg(Map<String, Object> args, String key) {
        if (args == null) return null;
        Object val = args.get(key);
        if (val == null) return null;
        String s = String.valueOf(val).trim();
        return (s.isEmpty() || "null".equalsIgnoreCase(s)) ? null : s;
    }

    public static Integer intArg(Map<String, Object> args, String key) {
        Double d = numArg(args, key);
        return d != null ? d.intValue() : null;
    }

    public static Long longArg(Map<String, Object> args, String key) {
        Double d = numArg(args, key);
        return d != null ? d.longValue() : null;
    }

    public static Double numArg(Map<String, Object> args, String key) {
        if (args == null) return null;
        Object val = args.get(key);
        if (val instanceof Number n) {
            return n.doubleValue();
        }
        if (val instanceof String s && !s.isBlank()) {
            try {
                return Double.parseDouble(s.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    public static Boolean boolArg(Map<String, Object> args, String key) {
        if (args == null) return null;
        Object val = args.get(key);
        if (val instanceof Boolean b) return b;
        if (val instanceof String s && !s.isBlank()) return Boolean.parseBoolean(s.trim());
        return null;
    }

    public static List<String> strListArg(Map<String, Object> args, String key) {
        if (args == null) return List.of();
        Object val = args.get(key);
        if (val instanceof List<?> list) {
            List<String> out = new ArrayList<>();
            for (Object item : list) {
                if (item != null && !String.valueOf(item).isBlank()) {
                    out.add(String.valueOf(item).trim());
                }
            }
            return out;
        }
        return List.of();
    }

    // --- Shared Goal Lifecycle Tools ---

    /**
     * Builds set_active_goal, mark_goal_achieved, and cancel_active_goal lifecycle tools.
     */
    public static List<AgentTool> createGoalLifecycleTools(
            AgentSessionContext session,
            Supplier<String> completionGuard) {
        return createGoalLifecycleTools(session, completionGuard, null);
    }

    /**
     * Builds set_active_goal, mark_goal_achieved, and cancel_active_goal lifecycle tools
     * with an optional cleanup hook when explicitly cancelled by the user.
     */
    public static List<AgentTool> createGoalLifecycleTools(
            AgentSessionContext session,
            Supplier<String> completionGuard,
            Runnable onCancel) {
        AgentTool setGoal = AgentTool.of(
                "set_active_goal",
                "Register the user's primary goal for this conversation when no active goal is currently IN_PROGRESS. Rejects with GOAL_LOCKED if a previous goal is still IN_PROGRESS.",
                Map.of("goal_description", strProp("Clear, concise description of the user's goal to achieve")),
                List.of("goal_description"),
                args -> {
                    String goalDesc = strArg(args, "goal_description");
                    if (goalDesc == null) {
                        return Map.of("success", false, "error", "goal_description is required");
                    }
                    if (session.getGoalStatus() == GoalStatus.IN_PROGRESS
                            && session.getActiveGoal() != null) {
                        return Map.of(
                                "success", false,
                                "error", "GOAL_LOCKED",
                                "active_goal", session.getActiveGoal(),
                                "goal_status", GoalStatus.IN_PROGRESS.name(),
                                "message", "Cannot accept or switch to a new goal while active goal is IN_PROGRESS: "
                                        + session.getActiveGoal());
                    }
                    session.startGoal(goalDesc);
                    return Map.of(
                            "success", true,
                            "active_goal", session.getActiveGoal(),
                            "goal_status", GoalStatus.IN_PROGRESS.name());
                });

        AgentTool markAchieved = AgentTool.of(
                "mark_goal_achieved",
                "Mark the active goal as ACHIEVED once all required actions and tool calls for the user's goal have completed cleanly. Once marked ACHIEVED, future turns may accept a new goal.",
                Map.of("completion_summary", strProp("Brief factual summary of how the goal was achieved")),
                List.of("completion_summary"),
                args -> {
                    String guardError = completionGuard != null ? completionGuard.get() : null;
                    if (guardError != null) {
                        return Map.of(
                                "success", false,
                                "error", "GOAL_NOT_YET_ACHIEVED",
                                "active_goal", session.getActiveGoal() != null ? session.getActiveGoal() : "",
                                "message", guardError);
                    }
                    String summary = strArg(args, "completion_summary");
                    session.markGoalAchieved();
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("success", true);
                    out.put("goal_status", GoalStatus.ACHIEVED.name());
                    out.put("active_goal", session.getActiveGoal() != null ? session.getActiveGoal() : "");
                    out.put("summary", summary != null ? summary : "Goal achieved");
                    return out;
                });

        AgentTool cancelGoal = AgentTool.of(
                "cancel_active_goal",
                "Cancel and discard the current IN_PROGRESS goal and any open draft ONLY when the user explicitly requests to cancel, discard, or abandon the active task. NEVER invoke this automatically to switch tasks unless explicitly cancelled by the user.",
                Map.of("cancellation_reason", strProp("User's reason for cancelling the active goal")),
                List.of("cancellation_reason"),
                args -> {
                    String prevGoal = session.getActiveGoal();
                    session.resetGoal();
                    if (onCancel != null) {
                        onCancel.run();
                    }
                    Map<String, Object> out = new LinkedHashMap<>();
                    out.put("success", true);
                    out.put("goal_status", GoalStatus.NONE.name());
                    out.put("cancelled_goal", prevGoal != null ? prevGoal : "");
                    out.put("message", "Active goal cancelled cleanly.");
                    return out;
                });

        return List.of(setGoal, markAchieved, cancelGoal);
    }

    /**
     * Shared RAG municipal knowledge base lookup tool used across Citizen, Staff, and Admin agents.
     */
    public static AgentTool createSearchKnowledgeTool(CivicRagService ragService) {
        return of(
                "search_civic_knowledge",
                "Search Bengaluru municipal RAG knowledge base (BBMP, BESCOM, BWSSB procedures, SLAs, rules, helplines).",
                Map.of("query", strProp("Search query about municipal rules, SLAs, departments, or procedures")),
                List.of("query"),
                args -> {
                    if (ragService == null) {
                        return Map.of("success", false, "error", "RAG service unavailable in this test instance");
                    }
                    String query = strArg(args, "query");
                    if (query == null) {
                        return Map.of("success", false, "error", "query is required");
                    }
                    List<Document> docs = ragService.retrieveCivicKnowledge(query, 4);
                    List<Map<String, Object>> snippets = new ArrayList<>();
                    List<String> citations = new ArrayList<>();
                    for (Document doc : docs) {
                        String source = String.valueOf(doc.getMetadata().getOrDefault("source", "Civic Knowledge Base"));
                        citations.add(source);
                        snippets.add(Map.of(
                                "source", source,
                                "content", doc.getText() != null ? doc.getText() : ""));
                    }
                    return Map.of(
                            "success", true,
                            "count", snippets.size(),
                            "citations", citations,
                            "documents", snippets);
                });
    }
}
