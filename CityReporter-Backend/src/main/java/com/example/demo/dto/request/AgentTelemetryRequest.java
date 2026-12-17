package com.example.demo.dto.request;

import java.util.ArrayList;
import java.util.List;

public class AgentTelemetryRequest {

    private String sessionId;
    private String activeAgent;
    private String model;
    private int promptTokens;
    private int completionTokens;
    private int totalTokens;
    private List<String> toolsCalled = new ArrayList<>();
    private String action;
    private long durationMs;

    public AgentTelemetryRequest() {}

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getActiveAgent() { return activeAgent; }
    public void setActiveAgent(String activeAgent) { this.activeAgent = activeAgent; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public int getPromptTokens() { return promptTokens; }
    public void setPromptTokens(int promptTokens) { this.promptTokens = promptTokens; }

    public int getCompletionTokens() { return completionTokens; }
    public void setCompletionTokens(int completionTokens) { this.completionTokens = completionTokens; }

    public int getTotalTokens() { return totalTokens; }
    public void setTotalTokens(int totalTokens) { this.totalTokens = totalTokens; }

    public List<String> getToolsCalled() { return toolsCalled; }
    public void setToolsCalled(List<String> toolsCalled) { this.toolsCalled = toolsCalled; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
}
