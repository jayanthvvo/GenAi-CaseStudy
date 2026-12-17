package com.cityreporter.ai.agent;

/**
 * Lifecycle state of the active goal inside a chat session.
 * While {@link #IN_PROGRESS}, the agent locks onto the active goal
 * and refuses new unrelated goals until it reaches {@link #ACHIEVED}.
 */
public enum GoalStatus {
    NONE,
    IN_PROGRESS,
    ACHIEVED
}
