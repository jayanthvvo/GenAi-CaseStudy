package com.cityreporter.ai.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;

import java.util.*;

public class ChatRequestDto {

    @NotBlank(message = "Message must not be empty")
    private String message;

    @NotBlank(message = "Session ID is required")
    @JsonProperty("session_id")
    @JsonAlias("sessionId")
    private String sessionId;

    @JsonProperty("auth_token")
    @JsonAlias("authToken")
    private String authToken;

    private Double latitude;
    private Double longitude;

    @JsonProperty("address_text")
    @JsonAlias("addressText")
    private String addressText;

    @JsonProperty("attachment_keys")
    @JsonAlias("attachmentKeys")
    private List<String> attachmentKeys = new ArrayList<>();

    @JsonProperty("user_name")
    @JsonAlias("userName")
    private String userName;

    @JsonProperty("user_email")
    @JsonAlias("userEmail")
    private String userEmail;

    @JsonProperty("user_role")
    @JsonAlias("userRole")
    private String userRole;

    @JsonProperty("user_id")
    @JsonAlias("userId")
    private Long userId;

    @JsonProperty("persona")
    @JsonAlias({"agent_persona", "agentPersona", "agentType"})
    private String persona;

    @JsonProperty("recent_messages")
    @JsonAlias("recentMessages")
    private List<Map<String, Object>> recentMessages = new ArrayList<>();

    public ChatRequestDto() {}

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }

    public String getAuthToken() { return authToken; }
    public void setAuthToken(String authToken) { this.authToken = authToken; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public String getAddressText() { return addressText; }
    public void setAddressText(String addressText) { this.addressText = addressText; }

    public List<String> getAttachmentKeys() { return attachmentKeys; }
    public void setAttachmentKeys(List<String> attachmentKeys) { this.attachmentKeys = attachmentKeys; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getUserEmail() { return userEmail; }
    public void setUserEmail(String userEmail) { this.userEmail = userEmail; }

    public String getUserRole() { return userRole; }
    public void setUserRole(String userRole) { this.userRole = userRole; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getPersona() { return persona; }
    public void setPersona(String persona) { this.persona = persona; }

    public List<Map<String, Object>> getRecentMessages() { return recentMessages; }
    public void setRecentMessages(List<Map<String, Object>> recentMessages) { this.recentMessages = recentMessages; }
}
