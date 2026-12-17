package com.example.demo.dto.request;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

public class SaveChatMessageRequest {

    @NotBlank(message = "Session ID is required")
    private String sessionId;

    private String userEmail;

    @NotBlank(message = "Sender is required (USER or ASSISTANT)")
    private String sender;

    @NotBlank(message = "Message text is required")
    private String messageText;

    private String activeAgent;

    private List<String> toolsCalled;

    private Integer tokensUsed;

    private String model;

    public SaveChatMessageRequest() {}

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }

    public String getMessageText() { return messageText; }
    public void setMessageText(String messageText) { this.messageText = messageText; }

    public String getActiveAgent() { return activeAgent; }
    public void setActiveAgent(String activeAgent) { this.activeAgent = activeAgent; }

    public List<String> getToolsCalled() { return toolsCalled; }
    public void setToolsCalled(List<String> toolsCalled) { this.toolsCalled = toolsCalled; }

    public Integer getTokensUsed() { return tokensUsed; }
    public void setTokensUsed(Integer tokensUsed) { this.tokensUsed = tokensUsed; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
}
