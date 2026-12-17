package com.cityreporter.ai.graph;

import com.cityreporter.ai.dto.IssueDraftDto;
import org.bsc.langgraph4j.state.AgentState;

import java.util.*;

/**
 * LangGraph AgentState implementation for Bengaluru Civic Issue Assistant.
 * Represents the conversational graph state across multi-agent turns.
 */
public class CivicGraphState extends AgentState {

    public static final String KEY_USER_MESSAGE = "user_message";
    public static final String KEY_SESSION_ID = "session_id";
    public static final String KEY_AUTH_TOKEN = "auth_token";
    public static final String KEY_USER_ROLE = "user_role";
    public static final String KEY_USER_NAME = "user_name";
    public static final String KEY_USER_EMAIL = "user_email";
    public static final String KEY_DRAFT = "draft";
    public static final String KEY_ACTIVE_AGENT = "active_agent";
    public static final String KEY_NEXT_NODE = "next_node";
    public static final String KEY_TOOLS_CALLED = "tools_called";
    public static final String KEY_CITATIONS = "citations";
    public static final String KEY_REPLY = "reply";
    public static final String KEY_DIAGNOSTICS_SATISFIED = "diagnostics_satisfied";
    public static final String KEY_DUPLICATE_CHECKED = "duplicate_checked";
    public static final String KEY_NEARBY_CANDIDATES = "nearby_candidates";
    public static final String KEY_TRACKING_NUMBER = "tracking_number";
    public static final String KEY_CREATED_ISSUE_ID = "created_issue_id";
    public static final String KEY_IS_COMPLETE = "is_complete";
    public static final String KEY_REQUIRES_CONFIRMATION = "requires_confirmation";
    public static final String KEY_REQUIRES_PHOTO = "requires_photo";

    private final Map<String, Object> mutableData;

    public CivicGraphState(Map<String, Object> initData) {
        super(initData != null ? initData : Collections.emptyMap());
        this.mutableData = initData != null ? new HashMap<>(initData) : new HashMap<>();
        if (!mutableData.containsKey(KEY_TOOLS_CALLED)) {
            mutableData.put(KEY_TOOLS_CALLED, new ArrayList<String>());
        }
        if (!mutableData.containsKey(KEY_CITATIONS)) {
            mutableData.put(KEY_CITATIONS, new ArrayList<Map<String, String>>());
        }
        if (!mutableData.containsKey(KEY_DRAFT)) {
            mutableData.put(KEY_DRAFT, new IssueDraftDto());
        }
    }

    public Map<String, Object> toMap() {
        return new HashMap<>(mutableData);
    }

    public String getUserMessage() {
        return (String) mutableData.getOrDefault(KEY_USER_MESSAGE, "");
    }

    public void setUserMessage(String msg) {
        mutableData.put(KEY_USER_MESSAGE, msg);
    }

    public String getSessionId() {
        return (String) mutableData.getOrDefault(KEY_SESSION_ID, "");
    }

    public void setSessionId(String sessionId) {
        mutableData.put(KEY_SESSION_ID, sessionId);
    }

    public String getAuthToken() {
        return (String) mutableData.get(KEY_AUTH_TOKEN);
    }

    public void setAuthToken(String token) {
        mutableData.put(KEY_AUTH_TOKEN, token);
    }

    public String getUserRole() {
        return (String) mutableData.getOrDefault(KEY_USER_ROLE, "ROLE_RESIDENT");
    }

    public void setUserRole(String role) {
        mutableData.put(KEY_USER_ROLE, role);
    }

    public String getUserName() {
        return (String) mutableData.getOrDefault(KEY_USER_NAME, "Bengaluru Citizen");
    }

    public void setUserName(String name) {
        mutableData.put(KEY_USER_NAME, name);
    }

    public String getUserEmail() {
        return (String) mutableData.get(KEY_USER_EMAIL);
    }

    public void setUserEmail(String email) {
        mutableData.put(KEY_USER_EMAIL, email);
    }

    public IssueDraftDto getDraft() {
        Object d = mutableData.get(KEY_DRAFT);
        if (d instanceof IssueDraftDto) return (IssueDraftDto) d;
        IssueDraftDto newDraft = new IssueDraftDto();
        mutableData.put(KEY_DRAFT, newDraft);
        return newDraft;
    }

    public void setDraft(IssueDraftDto draft) {
        mutableData.put(KEY_DRAFT, draft);
    }

    public String getActiveAgent() {
        return (String) mutableData.getOrDefault(KEY_ACTIVE_AGENT, "ORCHESTRATOR");
    }

    public void setActiveAgent(String agent) {
        mutableData.put(KEY_ACTIVE_AGENT, agent);
    }

    public String getNextNode() {
        return (String) mutableData.getOrDefault(KEY_NEXT_NODE, "END");
    }

    public void setNextNode(String next) {
        mutableData.put(KEY_NEXT_NODE, next);
    }

    @SuppressWarnings("unchecked")
    public List<String> getToolsCalled() {
        Object t = mutableData.get(KEY_TOOLS_CALLED);
        if (t instanceof List) return (List<String>) t;
        List<String> list = new ArrayList<>();
        mutableData.put(KEY_TOOLS_CALLED, list);
        return list;
    }

    public void recordTool(String toolName) {
        List<String> tools = getToolsCalled();
        if (!tools.contains(toolName)) {
            tools.add(toolName);
        }
    }

    public void setToolsCalled(List<String> tools) {
        mutableData.put(KEY_TOOLS_CALLED, tools != null ? tools : new ArrayList<>());
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, String>> getCitations() {
        Object c = mutableData.get(KEY_CITATIONS);
        if (c instanceof List) return (List<Map<String, String>>) c;
        List<Map<String, String>> list = new ArrayList<>();
        mutableData.put(KEY_CITATIONS, list);
        return list;
    }

    public void setCitations(List<Map<String, String>> citations) {
        mutableData.put(KEY_CITATIONS, citations);
    }

    public String getReply() {
        return (String) mutableData.get(KEY_REPLY);
    }

    public void setReply(String reply) {
        mutableData.put(KEY_REPLY, reply);
    }

    public boolean isDiagnosticsSatisfied() {
        return Boolean.TRUE.equals(mutableData.get(KEY_DIAGNOSTICS_SATISFIED));
    }

    public void setDiagnosticsSatisfied(boolean val) {
        mutableData.put(KEY_DIAGNOSTICS_SATISFIED, val);
    }

    public boolean isDuplicateChecked() {
        return Boolean.TRUE.equals(mutableData.get(KEY_DUPLICATE_CHECKED));
    }

    public void setDuplicateChecked(boolean val) {
        mutableData.put(KEY_DUPLICATE_CHECKED, val);
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getNearbyCandidates() {
        Object c = mutableData.get(KEY_NEARBY_CANDIDATES);
        if (c instanceof List) return (List<Map<String, Object>>) c;
        return Collections.emptyList();
    }

    public void setNearbyCandidates(List<Map<String, Object>> candidates) {
        mutableData.put(KEY_NEARBY_CANDIDATES, candidates);
    }

    public String getTrackingNumber() {
        return (String) mutableData.get(KEY_TRACKING_NUMBER);
    }

    public void setTrackingNumber(String trackingNumber) {
        mutableData.put(KEY_TRACKING_NUMBER, trackingNumber);
    }

    public Long getCreatedIssueId() {
        Object id = mutableData.get(KEY_CREATED_ISSUE_ID);
        if (id instanceof Number) return ((Number) id).longValue();
        return null;
    }

    public void setCreatedIssueId(Long id) {
        mutableData.put(KEY_CREATED_ISSUE_ID, id);
    }

    public boolean isComplete() {
        return Boolean.TRUE.equals(mutableData.get(KEY_IS_COMPLETE));
    }

    public void setComplete(boolean val) {
        mutableData.put(KEY_IS_COMPLETE, val);
    }

    public boolean isRequiresConfirmation() {
        return Boolean.TRUE.equals(mutableData.get(KEY_REQUIRES_CONFIRMATION));
    }

    public void setRequiresConfirmation(boolean val) {
        mutableData.put(KEY_REQUIRES_CONFIRMATION, val);
    }

    public boolean isRequiresPhoto() {
        return Boolean.TRUE.equals(mutableData.get(KEY_REQUIRES_PHOTO));
    }

    public void setRequiresPhoto(boolean val) {
        mutableData.put(KEY_REQUIRES_PHOTO, val);
    }
}
