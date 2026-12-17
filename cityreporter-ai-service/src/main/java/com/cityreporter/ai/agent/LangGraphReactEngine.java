package com.cityreporter.ai.agent;

import com.cityreporter.ai.client.OpenAiApiClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import org.bsc.langgraph4j.CompiledGraph;
import org.bsc.langgraph4j.GraphDefinition;
import org.bsc.langgraph4j.StateGraph;
import org.bsc.langgraph4j.action.AsyncEdgeAction;
import org.bsc.langgraph4j.action.AsyncNodeAction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Shared LangGraph4j ReAct execution engine used by Citizen, Staff, and Admin agents.
 * Runs a true LLM-driven observation-reasoning-action loop:
 * START -> agent_reason -> (TOOLS -> tool_executor -> agent_reason | END -> END).
 */
@Component
public class LangGraphReactEngine {

    private static final Logger log = LoggerFactory.getLogger(LangGraphReactEngine.class);
    private static final int MAX_TOOL_CYCLES = 10;
    private static final Set<String> GOAL_GATE_EXEMPT_TOOLS = Set.of(
            "set_active_goal", "mark_goal_achieved", "cancel_active_goal", "get_user_profile");

    private final OpenAiApiClient openAiClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public LangGraphReactEngine(OpenAiApiClient openAiClient, ObjectMapper objectMapper) {
        this.openAiClient = openAiClient;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    public LangGraphReactEngine(OpenAiApiClient openAiClient) {
        this(openAiClient, new ObjectMapper());
    }

    public record ExecutionOutcome(
            boolean success,
            String reply,
            String errorMessage,
            List<String> toolsCalled,
            List<String> citations,
            int promptTokens,
            int completionTokens,
            int totalTokens) {

        public List<Map<String, String>> toCitationMaps() {
            if (citations == null || citations.isEmpty()) {
                return List.of();
            }
            List<Map<String, String>> out = new ArrayList<>();
            for (String src : citations) {
                out.add(Map.of("source", src));
            }
            return out;
        }

        public Map<String, Integer> toTokenMetricsMap() {
            Map<String, Integer> metrics = new LinkedHashMap<>();
            metrics.put("prompt_tokens", promptTokens);
            metrics.put("completion_tokens", completionTokens);
            metrics.put("total_tokens", totalTokens);
            return metrics;
        }
    }

    /**
     * Executes one full user turn through a compiled LangGraph ReAct StateGraph.
     *
     * @param userMessage               Raw user prompt for this turn
     * @param session                   Session state holding OpenAI conversation history and goal lock
     * @param systemInstructionSupplier Dynamic supplier evaluated before every agent_reason step
     * @param tools                     Available tools declared to the LLM for this agent
     * @return Outcome with final LLM response, called tool log, citations, and token usage
     */
    public ExecutionOutcome runTurn(
            String userMessage,
            AgentSessionContext session,
            Supplier<String> systemInstructionSupplier,
            List<AgentTool> tools) {

        Map<String, AgentTool> toolMap = new LinkedHashMap<>();
        List<Map<String, Object>> declarations = new ArrayList<>();
        for (AgentTool tool : tools) {
            toolMap.put(tool.name(), tool);
            declarations.add(tool.declaration());
        }

        int rollbackPoint = session.getContents().size();
        session.getContents().add(Map.of(
                "role", "user",
                "content", userMessage));

        Set<String> citationsCollector = new LinkedHashSet<>();

        try {
            CompiledGraph<ReactLoopState> compiled = buildGraph(
                    session, systemInstructionSupplier, declarations, toolMap, citationsCollector);

            Map<String, Object> initData = new LinkedHashMap<>();
            initData.put(ReactLoopState.KEY_ITERATION, 0);
            initData.put(ReactLoopState.KEY_PENDING_CALLS, List.of());
            initData.put(ReactLoopState.KEY_TOOLS_CALLED, List.of());
            initData.put(ReactLoopState.KEY_CITATIONS, List.of());
            initData.put(ReactLoopState.KEY_PROMPT_TOKENS, 0);
            initData.put(ReactLoopState.KEY_COMPLETION_TOKENS, 0);
            initData.put(ReactLoopState.KEY_TOTAL_TOKENS, 0);

            ReactLoopState finalState = compiled.invoke(initData)
                    .orElseThrow(() -> new IllegalStateException("LangGraph returned empty state"));

            if (finalState.getErrorMessage() != null && !finalState.getErrorMessage().isBlank()) {
                if (finalState.getToolsCalled().isEmpty()) {
                    session.rollbackContents(rollbackPoint);
                } else {
                    session.getContents().add(Map.of(
                            "role", "assistant",
                            "content", finalState.getReplyText()));
                }
                return new ExecutionOutcome(
                        false,
                        finalState.getReplyText(),
                        finalState.getErrorMessage(),
                        finalState.getToolsCalled(),
                        new ArrayList<>(citationsCollector),
                        finalState.getPromptTokens(),
                        finalState.getCompletionTokens(),
                        finalState.getTotalTokens());
            }

            return new ExecutionOutcome(
                    true,
                    finalState.getReplyText(),
                    null,
                    finalState.getToolsCalled(),
                    new ArrayList<>(citationsCollector),
                    finalState.getPromptTokens(),
                    finalState.getCompletionTokens(),
                    finalState.getTotalTokens());

        } catch (Exception e) {
            log.error("LangGraph ReAct execution failed: {}", e.getMessage(), e);
            session.rollbackContents(rollbackPoint);
            return new ExecutionOutcome(
                    false,
                    "AI reasoning failed before completing the request: " + e.getMessage(),
                    e.getMessage(),
                    List.of(),
                    List.of(),
                    0, 0, 0);
        }
    }

    private CompiledGraph<ReactLoopState> buildGraph(
            AgentSessionContext session,
            Supplier<String> systemInstructionSupplier,
            List<Map<String, Object>> declarations,
            Map<String, AgentTool> toolMap,
            Set<String> citationsCollector) throws Exception {

        StateGraph<ReactLoopState> graph = new StateGraph<>(ReactLoopState::new);

        graph.addNode("agent_reason", AsyncNodeAction.node_async(state ->
                runAgentReasonNode(state, session, systemInstructionSupplier, declarations)));

        graph.addNode("tool_executor", AsyncNodeAction.node_async(state ->
                runToolExecutorNode(state, session, toolMap, citationsCollector)));

        graph.addEdge(GraphDefinition.START, "agent_reason");

        graph.addConditionalEdges(
                "agent_reason",
                AsyncEdgeAction.edge_async(state -> {
                    if (state.getErrorMessage() != null && !state.getErrorMessage().isBlank()) {
                        return "END";
                    }
                    if (!state.getPendingCalls().isEmpty() && state.getIteration() <= MAX_TOOL_CYCLES) {
                        return "TOOLS";
                    }
                    return "END";
                }),
                Map.of(
                        "TOOLS", "tool_executor",
                        "END", GraphDefinition.END));

        graph.addEdge("tool_executor", "agent_reason");
        return graph.compile();
    }

    private Map<String, Object> runAgentReasonNode(
            ReactLoopState state,
            AgentSessionContext session,
            Supplier<String> systemInstructionSupplier,
            List<Map<String, Object>> declarations) {

        int nextIteration = state.getIteration() + 1;
        String sysPrompt = systemInstructionSupplier.get();

        // Enforce a graceful summary turn if max tool cycles was reached
        boolean atLimit = state.getIteration() >= MAX_TOOL_CYCLES;
        List<Map<String, Object>> effectiveDeclarations = atLimit ? List.of() : declarations;

        OpenAiApiClient.ToolTurnResult result = openAiClient.generateWithTools(
                sysPrompt, session.getContents(), effectiveDeclarations);

        int promptTokens = state.getPromptTokens() + result.promptTokens();
        int completionTokens = state.getCompletionTokens() + result.completionTokens();
        int totalTokens = state.getTotalTokens() + result.totalTokens();

        if (!result.success()) {
            Map<String, Object> failOut = new LinkedHashMap<>();
            failOut.put(ReactLoopState.KEY_ITERATION, nextIteration);
            failOut.put(ReactLoopState.KEY_PENDING_CALLS, List.of());
            failOut.put(ReactLoopState.KEY_ERROR_MESSAGE, result.errorMessage());
            failOut.put(ReactLoopState.KEY_REPLY_TEXT,
                    "Unable to reach the corporate OpenAI reasoning engine (" + result.errorMessage()
                            + "). Please verify your OPENAI_API_KEY and gateway URL or try again.");
            failOut.put(ReactLoopState.KEY_PROMPT_TOKENS, promptTokens);
            failOut.put(ReactLoopState.KEY_COMPLETION_TOKENS, completionTokens);
            failOut.put(ReactLoopState.KEY_TOTAL_TOKENS, totalTokens);
            return failOut;
        }

        if (result.rawModelContent() != null && !result.rawModelContent().isEmpty()) {
            session.getContents().add(result.rawModelContent());
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put(ReactLoopState.KEY_ITERATION, nextIteration);
        out.put(ReactLoopState.KEY_PROMPT_TOKENS, promptTokens);
        out.put(ReactLoopState.KEY_COMPLETION_TOKENS, completionTokens);
        out.put(ReactLoopState.KEY_TOTAL_TOKENS, totalTokens);

        if (!atLimit && !result.functionCalls().isEmpty()) {
            out.put(ReactLoopState.KEY_PENDING_CALLS, result.functionCalls());
        } else {
            out.put(ReactLoopState.KEY_PENDING_CALLS, List.of());
            out.put(ReactLoopState.KEY_REPLY_TEXT,
                    (result.text() != null && !result.text().isBlank())
                            ? result.text()
                            : "I processed your request.");
        }
        return out;
    }

    private Map<String, Object> runToolExecutorNode(
            ReactLoopState state,
            AgentSessionContext session,
            Map<String, AgentTool> toolMap,
            Set<String> citationsCollector) {

        List<OpenAiApiClient.FunctionCallPart> calls = state.getPendingCalls();
        List<String> toolsCalled = new ArrayList<>(state.getToolsCalled());
        int callIdx = 0;

        for (OpenAiApiClient.FunctionCallPart call : calls) {
            toolsCalled.add(call.name());
            Map<String, Object> toolResult;
            AgentTool tool = toolMap.get(call.name());

            if (tool == null) {
                toolResult = Map.of("success", false, "error", "Unknown tool: " + call.name());
            } else if (!GOAL_GATE_EXEMPT_TOOLS.contains(call.name())
                    && session.getGoalStatus() == GoalStatus.NONE) {
                toolResult = Map.of(
                        "success", false,
                        "error", "GOAL_NOT_SET",
                        "message", "Call set_active_goal first to register the user's active goal before calling " + call.name());
            } else {
                try {
                    toolResult = tool.execute(call.args());
                } catch (Exception ex) {
                    log.warn("Tool {} execution threw exception: {}", call.name(), ex.getMessage());
                    toolResult = Map.of("success", false, "error", ex.getMessage());
                }
            }

            if (toolResult.get("tool_tag") instanceof String tag && !tag.isBlank()) {
                toolsCalled.add(tag);
            }
            if (toolResult.get("citations") instanceof List<?> cList) {
                for (Object item : cList) {
                    if (item != null) {
                        citationsCollector.add(String.valueOf(item));
                    }
                }
            }

            Map<String, Object> toolMessage = new LinkedHashMap<>();
            toolMessage.put("role", "tool");
            toolMessage.put("tool_call_id", (call.id() != null && !call.id().isBlank()) ? call.id() : "call_" + callIdx);
            toolMessage.put("content", serializeResult(toolResult));
            session.getContents().add(toolMessage);
            callIdx++;
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put(ReactLoopState.KEY_PENDING_CALLS, List.of());
        out.put(ReactLoopState.KEY_TOOLS_CALLED, toolsCalled);
        out.put(ReactLoopState.KEY_CITATIONS, new ArrayList<>(citationsCollector));
        return out;
    }

    private String serializeResult(Map<String, Object> toolResult) {
        try {
            return objectMapper.writeValueAsString(toolResult);
        } catch (Exception e) {
            return "{\"success\":false,\"error\":\"Serialization error\"}";
        }
    }
}
