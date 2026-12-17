package com.cityreporter.ai.agent;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Bounded, concurrency-safe session store shared across Citizen, Staff, and Admin agents.
 * Prevents unbounded memory growth and synchronizes session teardown with in-flight turns.
 */
public class AgentSessionRegistry<S extends AgentSessionContext> {

    private static final int MAX_SESSIONS = 500;

    private final Map<String, S> sessions = Collections.synchronizedMap(
            new LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, S> eldest) {
                    return size() > MAX_SESSIONS;
                }
            });

    private final Supplier<S> factory;

    public AgentSessionRegistry(Supplier<S> factory) {
        this.factory = factory;
    }

    public S getOrCreate(String sessionId) {
        synchronized (sessions) {
            S existing = sessions.get(sessionId);
            if (existing == null || existing.isCleared()) {
                existing = factory.get();
                sessions.put(sessionId, existing);
            }
            return existing;
        }
    }

    public S getIfPresent(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return null;
        }
        synchronized (sessions) {
            S existing = sessions.get(sessionId);
            return (existing != null && !existing.isCleared()) ? existing : null;
        }
    }

    public void clear(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        S removed;
        synchronized (sessions) {
            removed = sessions.remove(sessionId);
        }
        if (removed != null) {
            synchronized (removed) {
                removed.markCleared();
                removed.resetGoal();
            }
        }
    }
}
