package com.trading.gateway;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import quickfix.SessionID;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe registry for active FIX sessions.
 * Tracks sessions by their TargetCompID for routing outbound FIX messages.
 * Manages outbound sequence numbers per session to prevent gaps and duplicates.
 */
@Slf4j
@Component
public class SessionRegistry {

    private final ConcurrentHashMap<String, SessionID> sessions = new ConcurrentHashMap<>();

    /**
     * Tracks outbound sequence numbers per session.
     * This ensures orderly message delivery even with concurrent Kafka consumers.
     */
    private final ConcurrentHashMap<String, AtomicInteger> outboundSeqNumbers = new ConcurrentHashMap<>();

    /**
     * Register a new FIX session.
     *
     * @param sessionId the QuickFIX SessionID to register
     */
    public void register(SessionID sessionId) {
        String targetCompId = sessionId.getTargetCompID();
        sessions.put(targetCompId, sessionId);

        // Initialize sequence number counter for outbound messages (starts at 1)
        outboundSeqNumbers.putIfAbsent(targetCompId, new AtomicInteger(1));

        log.debug("Registered session: targetCompId={}, sessionId={}, outboundSeqStart=1",
                targetCompId, sessionId);
    }

    /**
     * Deregister a FIX session by TargetCompID.
     *
     * @param targetCompId the target component ID
     */
    public void deregister(String targetCompId) {
        sessions.remove(targetCompId);
        outboundSeqNumbers.remove(targetCompId);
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
     * Get the next outbound sequence number for a session (thread-safe increment).
     * This ensures messages are sent in order even with concurrent producers.
     *
     * @param targetCompId the target component ID
     * @return the next sequence number, or -1 if session not found
     */
    public int getNextOutboundSeqNum(String targetCompId) {
        AtomicInteger seqNum = outboundSeqNumbers.get(targetCompId);
        if (seqNum == null) {
            log.warn("Session not found for seqNum tracking: targetCompId={}", targetCompId);
            return -1;
        }
        return seqNum.getAndIncrement();
    }

    /**
     * Reset outbound sequence number for a session (used on logon or sequence
     * reset).
     *
     * @param targetCompId the target component ID
     * @param newSeqNum    the new sequence number to set
     */
    public void resetOutboundSeqNum(String targetCompId, int newSeqNum) {
        AtomicInteger seqNum = outboundSeqNumbers.get(targetCompId);
        if (seqNum != null) {
            seqNum.set(newSeqNum);
            log.info("Reset outbound sequence number: targetCompId={}, newSeqNum={}",
                    targetCompId, newSeqNum);
        }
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
