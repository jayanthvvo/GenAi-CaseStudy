package com.example.demo.dto.response;

import com.example.demo.model.ChatMessage;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ChatMessageDto {

    private Long id;
    private String sessionId;
    private Long userId;
    private String userEmail;
    private String sender;
    private String messageText;
    private String activeAgent;
    private List<String> toolsCalled;
    private Integer tokensUsed;
    private String model;
    private LocalDateTime createdAt;

    public ChatMessageDto() {}

    public static ChatMessageDto fromEntity(ChatMessage entity) {
        ChatMessageDto dto = new ChatMessageDto();
        dto.setId(entity.getId());
        dto.setSessionId(entity.getSessionId());
        if (entity.getUser() != null) {
            dto.setUserId(entity.getUser().getId());
            dto.setUserEmail(entity.getUser().getEmail());
        }
        dto.setSender(entity.getSender());
        dto.setMessageText(entity.getMessageText());
        dto.setActiveAgent(entity.getActiveAgent());
        if (entity.getToolsCalled() != null && !entity.getToolsCalled().isBlank()) {
            dto.setToolsCalled(Arrays.asList(entity.getToolsCalled().split("\\s*,\\s*")));
        } else {
            dto.setToolsCalled(Collections.emptyList());
        }
        dto.setTokensUsed(entity.getTokensUsed());
        dto.setModel(entity.getModel());
        dto.setCreatedAt(entity.getCreatedAt());
        return dto;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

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

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
