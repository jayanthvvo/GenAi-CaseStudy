package com.cityreporter.ai.state;

import com.cityreporter.ai.dto.IssueDraftDto;

import java.util.*;

public class CivicAgentState {

    public record Message(String role, String content) {}

    private String sessionId;
    private List<Message> messages = new ArrayList<>();
    private String activeAgent = "ORCHESTRATOR";
    private IssueDraftDto draft = new IssueDraftDto();

    private boolean isLocationResolved = false;
    private boolean isDuplicateChecked = false;
    private boolean areDiagnosticsSatisfied = false;
    private boolean isPhotoAttached = false;
    private boolean isUserConfirmed = false;

    private List<Map<String, Object>> nearbyCandidates = new ArrayList<>();
    private List<String> toolsCalled = new ArrayList<>();
    private List<Map<String, String>> citations = new ArrayList<>();

    private String trackingNumber;
    private Integer createdIssueId;
    private String errorMessage;

    private String authToken;
    private String userName;
    private String userEmail;
    private String userRole;

    public CivicAgentState() {}

    public CivicAgentState(String sessionId) {
        this.sessionId = sessionId;
    }

    public void recordTool(String toolName) {
        if (!toolsCalled.contains(toolName)) {
            toolsCalled.add(toolName);
        }
    }

    public void addMessage(String role, String content) {
        messages.add(new Message(role, content));
    }

    // Getters and Setters
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public List<Message> getMessages() { return messages; }
    public void setMessages(List<Message> messages) { this.messages = messages; }

    public String getActiveAgent() { return activeAgent; }
    public void setActiveAgent(String activeAgent) { this.activeAgent = activeAgent; }

    public IssueDraftDto getDraft() { return draft; }
    public void setDraft(IssueDraftDto draft) { this.draft = draft; }

    public boolean isLocationResolved() { return isLocationResolved; }
    public void setLocationResolved(boolean locationResolved) { isLocationResolved = locationResolved; }

    public boolean isDuplicateChecked() { return isDuplicateChecked; }
    public void setDuplicateChecked(boolean duplicateChecked) { isDuplicateChecked = duplicateChecked; }

    public boolean areDiagnosticsSatisfied() { return areDiagnosticsSatisfied; }
    public void setAreDiagnosticsSatisfied(boolean areDiagnosticsSatisfied) { this.areDiagnosticsSatisfied = areDiagnosticsSatisfied; }

    public boolean isPhotoAttached() { return isPhotoAttached; }
    public void setPhotoAttached(boolean photoAttached) { isPhotoAttached = photoAttached; }

    public boolean isUserConfirmed() { return isUserConfirmed; }
    public void setUserConfirmed(boolean userConfirmed) { isUserConfirmed = userConfirmed; }

    public List<Map<String, Object>> getNearbyCandidates() { return nearbyCandidates; }
    public void setNearbyCandidates(List<Map<String, Object>> nearbyCandidates) { this.nearbyCandidates = nearbyCandidates; }

    public List<String> getToolsCalled() { return toolsCalled; }
    public void setToolsCalled(List<String> toolsCalled) { this.toolsCalled = toolsCalled; }

    public List<Map<String, String>> getCitations() { return citations; }
    public void setCitations(List<Map<String, String>> citations) { this.citations = citations; }

    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }

    public Integer getCreatedIssueId() { return createdIssueId; }
    public void setCreatedIssueId(Integer createdIssueId) { this.createdIssueId = createdIssueId; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public String getAuthToken() { return authToken; }
    public void setAuthToken(String authToken) { this.authToken = authToken; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public String getUserRole() { return userRole; }
    public void setUserRole(String userRole) { this.userRole = userRole; }
}
