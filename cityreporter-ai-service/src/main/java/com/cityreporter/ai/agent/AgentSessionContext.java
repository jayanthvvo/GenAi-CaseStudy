package com.cityreporter.ai.agent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Per-session conversational state shared across turns for Citizen, Staff, and Admin agents.
 * Tracks OpenAI multi-turn message history and strict goal lock status.
 */
public class AgentSessionContext {

    private static final int MAX_HISTORY_ENTRIES = 36;

    private final List<Map<String, Object>> contents = new ArrayList<>();

    private String activeGoal;
    private GoalStatus goalStatus = GoalStatus.NONE;
    private volatile boolean cleared = false;
    private volatile Long ownerUserId;

    public Long getOwnerUserId() {
        return ownerUserId;
    }

    public boolean claimOrVerifyOwner(Long userId) {
        if (userId == null) {
            return true;
        }
        if (this.ownerUserId == null) {
            this.ownerUserId = userId;
            return true;
        }
        return this.ownerUserId.equals(userId);
    }

    public boolean isCleared() {
        return cleared;
    }

    public void markCleared() {
        this.cleared = true;
    }

    public List<Map<String, Object>> getContents() {
        return contents;
    }

    public String getActiveGoal() {
        return activeGoal;
    }

    public GoalStatus getGoalStatus() {
        return goalStatus;
    }

    /**
     * Prepares session state at the beginning of a user turn.
     * Clears previously completed goals so a new turn can start a fresh goal,
     * while preserving any goal that is still {@link GoalStatus#IN_PROGRESS}.
     */
    public void prepareForNewUserTurn() {
        if (goalStatus == GoalStatus.ACHIEVED) {
            activeGoal = null;
            goalStatus = GoalStatus.NONE;
        }
        trimHistorySafely();
    }

    public void startGoal(String goalDescription) {
        this.activeGoal = goalDescription;
        this.goalStatus = GoalStatus.IN_PROGRESS;
    }

    public void markGoalAchieved() {
        this.goalStatus = GoalStatus.ACHIEVED;
    }

    public void resetGoal() {
        this.activeGoal = null;
        this.goalStatus = GoalStatus.NONE;
    }

    /**
     * Rolls back conversation history to a snapshot size if an LLM call fails mid-turn,
     * preventing malformed trailing user or functionCall turns.
     */
    public void rollbackContents(int targetSize) {
        while (contents.size() > targetSize && !contents.isEmpty()) {
            contents.remove(contents.size() - 1);
        }
    }

    private void trimHistorySafely() {
        if (contents.size() <= MAX_HISTORY_ENTRIES) {
            return;
        }
        int dropUntil = contents.size() - MAX_HISTORY_ENTRIES;
        while (dropUntil < contents.size()) {
            Map<String, Object> entry = contents.get(dropUntil);
            if ("user".equals(entry.get("role"))) {
                break;
            }
            dropUntil++;
        }
        if (dropUntil > 0 && dropUntil < contents.size()) {
            contents.subList(0, dropUntil).clear();
        }
    }
}
