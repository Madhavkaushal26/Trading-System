package com.trading.gateway;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import quickfix.SessionID;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe registry for active FIX sessions.
 * Tracks sessions by their TargetCompID for routing outbound FIX messages.
 */
@Slf4j
@Component
public class SessionRegistry {

    private final ConcurrentHashMap<String, SessionID> sessions = new ConcurrentHashMap<>();

    /**
     * Register a new FIX session.
     *
     * @param sessionId the QuickFIX SessionID to register
     */
    public void register(SessionID sessionId) {
        String targetCompId = sessionId.getTargetCompID();
        sessions.put(targetCompId, sessionId);
        log.debug("Registered session: targetCompId={}, sessionId={}", targetCompId, sessionId);
    }

    /**
     * Deregister a FIX session by TargetCompID.
     *
     * @param targetCompId the target component ID
     */
    public void deregister(String targetCompId) {
        sessions.remove(targetCompId);
        log.debug("Deregistered session: targetCompId={}", targetCompId);
    }

    /**
     * Retrieve a session by TargetCompID.
     *
     * @param targetCompId the target component ID
     * @return Optional containing the SessionID if found
     */
    public Optional<SessionID> get(String targetCompId) {
        return Optional.ofNullable(sessions.get(targetCompId));
    }

    /**
     * Get the first available session (for single-client scenarios).
     *
     * @return Optional containing any available SessionID
     */
    public Optional<SessionID> getAny() {
        return sessions.values().stream().findFirst();
    }

    /**
     * Check if any session is currently active.
     *
     * @return true if at least one session is registered
     */
    public boolean hasActiveSessions() {
        return !sessions.isEmpty();
    }

    /**
     * Get the count of active sessions.
     *
     * @return number of registered sessions
     */
    public int getActiveSessionCount() {
        return sessions.size();
    }
}
