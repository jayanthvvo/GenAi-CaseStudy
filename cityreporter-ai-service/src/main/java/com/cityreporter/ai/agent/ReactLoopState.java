package com.cityreporter.ai.agent;

import com.cityreporter.ai.client.OpenAiApiClient;
import java.util.List;
import java.util.Map;
import org.bsc.langgraph4j.state.AgentState;

/**
 * LangGraph4j state object flowing through the agent_reason <-> tool_executor ReAct loop.
 */
public class ReactLoopState extends AgentState {

    public static final String KEY_ITERATION = "iteration";
    public static final String KEY_PENDING_CALLS = "pending_calls";
    public static final String KEY_REPLY_TEXT = "reply_text";
    public static final String KEY_ERROR_MESSAGE = "error_message";
    public static final String KEY_TOOLS_CALLED = "tools_called";
    public static final String KEY_CITATIONS = "citations";
    public static final String KEY_PROMPT_TOKENS = "prompt_tokens";
    public static final String KEY_COMPLETION_TOKENS = "completion_tokens";
    public static final String KEY_TOTAL_TOKENS = "total_tokens";

    public ReactLoopState(Map<String, Object> initData) {
        super(initData);
    }

    public int getIteration() {
        return this.<Integer>value(KEY_ITERATION).orElse(0);
    }

    @SuppressWarnings("unchecked")
    public List<OpenAiApiClient.FunctionCallPart> getPendingCalls() {
        return this.<List<OpenAiApiClient.FunctionCallPart>>value(KEY_PENDING_CALLS).orElse(List.of());
    }

    public String getReplyText() {
        return this.<String>value(KEY_REPLY_TEXT).orElse("");
    }

    public String getErrorMessage() {
        return this.<String>value(KEY_ERROR_MESSAGE).orElse(null);
    }

    @SuppressWarnings("unchecked")
    public List<String> getToolsCalled() {
        return this.<List<String>>value(KEY_TOOLS_CALLED).orElse(List.of());
    }

    @SuppressWarnings("unchecked")
    public List<String> getCitations() {
        return this.<List<String>>value(KEY_CITATIONS).orElse(List.of());
    }

    public int getPromptTokens() {
        return this.<Integer>value(KEY_PROMPT_TOKENS).orElse(0);
    }

    public int getCompletionTokens() {
        return this.<Integer>value(KEY_COMPLETION_TOKENS).orElse(0);
    }

    public int getTotalTokens() {
        return this.<Integer>value(KEY_TOTAL_TOKENS).orElse(0);
    }
}
