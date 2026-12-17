package com.cityreporter.ai.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.*;

public class ChatResponseDto {

    @JsonProperty("session_id")
    @JsonAlias("sessionId")
    private String sessionId;

    @JsonProperty("reply_text")
    @JsonAlias("replyText")
    private String replyText;

    @JsonProperty("active_agent")
    @JsonAlias("activeAgent")
    private String activeAgent = "ORCHESTRATOR";

    @JsonProperty("persona")
    private String persona = "RESIDENT";

    private IssueDraftDto draft = new IssueDraftDto();

    @JsonProperty("nearby_candidates")
    @JsonAlias("nearbyCandidates")
    private List<Map<String, Object>> nearbyCandidates = new ArrayList<>();

    @JsonProperty("tracking_number")
    @JsonAlias("trackingNumber")
    private String trackingNumber;

    @JsonProperty("created_issue_id")
    @JsonAlias("createdIssueId")
    private Integer createdIssueId;

    @JsonProperty("is_complete")
    @JsonAlias("isComplete")
    private boolean isComplete = false;

    @JsonProperty("requires_photo")
    @JsonAlias("requiresPhoto")
    private boolean requiresPhoto = false;

    @JsonProperty("requires_confirmation")
    @JsonAlias("requiresConfirmation")
    private boolean requiresConfirmation = false;

    @JsonProperty("tools_called")
    @JsonAlias("toolsCalled")
    private List<String> toolsCalled = new ArrayList<>();

    private List<Map<String, String>> citations = new ArrayList<>();

    @JsonProperty("token_metrics")
    @JsonAlias("tokenMetrics")
    private Map<String, Integer> tokenMetrics = new HashMap<>();

    @JsonProperty("error_message")
    @JsonAlias("errorMessage")
    private String errorMessage;

    public ChatResponseDto() {}

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getReplyText() { return replyText; }
    public void setReplyText(String replyText) { this.replyText = replyText; }

    public String getActiveAgent() { return activeAgent; }
    public void setActiveAgent(String activeAgent) { this.activeAgent = activeAgent; }

    public String getPersona() { return persona; }
    public void setPersona(String persona) { this.persona = persona; }

    public IssueDraftDto getDraft() { return draft; }
    public void setDraft(IssueDraftDto draft) { this.draft = draft; }

    public List<Map<String, Object>> getNearbyCandidates() { return nearbyCandidates; }
    public void setNearbyCandidates(List<Map<String, Object>> nearbyCandidates) { this.nearbyCandidates = nearbyCandidates; }

    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }

    public Integer getCreatedIssueId() { return createdIssueId; }
    public void setCreatedIssueId(Integer createdIssueId) { this.createdIssueId = createdIssueId; }

    public boolean isComplete() { return isComplete; }
    public void setComplete(boolean complete) { isComplete = complete; }

    public boolean isRequiresPhoto() { return requiresPhoto; }
    public void setRequiresPhoto(boolean requiresPhoto) { this.requiresPhoto = requiresPhoto; }

    public boolean isRequiresConfirmation() { return requiresConfirmation; }
    public void setRequiresConfirmation(boolean requiresConfirmation) { this.requiresConfirmation = requiresConfirmation; }

    public List<String> getToolsCalled() { return toolsCalled; }
    public void setToolsCalled(List<String> toolsCalled) { this.toolsCalled = toolsCalled; }

    public List<Map<String, String>> getCitations() { return citations; }
    public void setCitations(List<Map<String, String>> citations) { this.citations = citations; }

    public Map<String, Integer> getTokenMetrics() { return tokenMetrics; }
    public void setTokenMetrics(Map<String, Integer> tokenMetrics) { this.tokenMetrics = tokenMetrics; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
