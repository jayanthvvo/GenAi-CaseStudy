package com.example.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public class SaveChatTurnRequest {

    @NotBlank(message = "Session ID is required")
    private String sessionId;

    private String userEmail;

    @NotBlank(message = "User message is required")
    private String userMessage;

    @NotBlank(message = "Assistant message is required")
    private String assistantMessage;

    private String activeAgent;

    private List<String> toolsCalled;

    private Integer promptTokens;

    private Integer completionTokens;

    private Integer totalTokens;

    private String model;

    private Long issueId;

    public SaveChatTurnRequest() {}

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public String getUserMessage() { return userMessage; }
    public void setUserMessage(String userMessage) { this.userMessage = userMessage; }

    public String getAssistantMessage() { return assistantMessage; }
    public void setAssistantMessage(String assistantMessage) { this.assistantMessage = assistantMessage; }

    public String getActiveAgent() { return activeAgent; }
    public Long getIssueId() { return issueId; }
    public void setIssueId(Long issueId) { this.issueId = issueId; }
    public void setActiveAgent(String activeAgent) { this.activeAgent = activeAgent; }

    public List<String> getToolsCalled() { return toolsCalled; }
    public void setToolsCalled(List<String> toolsCalled) { this.toolsCalled = toolsCalled; }

    public Integer getPromptTokens() { return promptTokens; }
    public void setPromptTokens(Integer promptTokens) { this.promptTokens = promptTokens; }

    public Integer getCompletionTokens() { return completionTokens; }
    public void setCompletionTokens(Integer completionTokens) { this.completionTokens = completionTokens; }

    public Integer getTotalTokens() { return totalTokens; }
    public void setTotalTokens(Integer totalTokens) { this.totalTokens = totalTokens; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
}
