package com.cityreporter.ai.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

public class UpvoteRequestDto {

    @JsonProperty("session_id")
    @JsonAlias("sessionId")
    private String sessionId;

    @NotNull
    @JsonProperty("issue_id")
    @JsonAlias("issueId")
    private Integer issueId;

    @JsonProperty("auth_token")
    @JsonAlias("authToken")
    private String authToken;

    public UpvoteRequestDto() {}

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public Integer getIssueId() { return issueId; }
    public void setIssueId(Integer issueId) { this.issueId = issueId; }

    public String getAuthToken() { return authToken; }
    public void setAuthToken(String authToken) { this.authToken = authToken; }
}
