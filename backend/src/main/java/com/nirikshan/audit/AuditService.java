package com.nirikshan.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Append-only Audit Service for NIRIKSHAN.
 *
 * Captures authentication, authorization denials, evidence operations, assessment runs,
 * and export actions. Maintains an in-memory tamper-evident cryptographic hash chain.
 *
 * Tamper-evidence notice: Hash chaining demonstrates sequential integrity within application
 * runtime; it does not replace hardware security modules or physical database write-once protection.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private static final int MAX_BUFFER_SIZE = 5000;

    private final ConcurrentLinkedDeque<AuditEvent> auditBuffer = new ConcurrentLinkedDeque<>();
    private volatile String lastHash = "0000000000000000000000000000000000000000000000000000000000000000";

    public synchronized AuditEvent recordEvent(
            String actorId,
            String actorRole,
            String actorDistrict,
            String actorState,
            String action,
            String entityType,
            String entityId,
            String correlationId,
            String outcome,
            String details) {

        UUID eventId = UUID.randomUUID();
        Instant now = Instant.now();
        String safeActorId = (actorId != null && !actorId.isBlank()) ? actorId.trim() : "anonymous";
        String safeRole = (actorRole != null) ? actorRole : "ROLE_ANONYMOUS";
        String safeAction = (action != null) ? action.toUpperCase() : "UNKNOWN_ACTION";
        String safeOutcome = (outcome != null) ? outcome.toUpperCase() : AuditEvent.OUTCOME_SUCCESS;
        String prevHash = this.lastHash;

        String currentHash = calculateHash(eventId, now, safeActorId, safeAction, entityType, entityId, safeOutcome, prevHash);
        this.lastHash = currentHash;

        AuditEvent event = new AuditEvent(
                eventId,
                now,
                safeActorId,
                safeRole,
                actorDistrict,
                actorState,
                safeAction,
                entityType,
                entityId,
                correlationId,
                safeOutcome,
                details,
                prevHash,
                currentHash
        );

        auditBuffer.addFirst(event);

        while (auditBuffer.size() > MAX_BUFFER_SIZE) {
            auditBuffer.pollLast();
        }

        log.info("AUDIT: [action={}, actor={}, role={}, entity={}:{}, outcome={}, correlationId={}]",
                safeAction, safeActorId, safeRole, entityType, entityId, safeOutcome, correlationId);

        return event;
    }

    public List<AuditEvent> queryEvents(
            String actionFilter,
            String actorIdFilter,
            String stateFilter,
            String districtFilter,
            int limit) {

        int max = (limit > 0 && limit <= 200) ? limit : 50;

        return auditBuffer.stream()
                .filter(e -> actionFilter == null || e.action().equalsIgnoreCase(actionFilter))
                .filter(e -> actorIdFilter == null || e.actorId().equalsIgnoreCase(actorIdFilter))
                .filter(e -> stateFilter == null || (e.actorState() != null && e.actorState().equalsIgnoreCase(stateFilter)))
                .filter(e -> districtFilter == null || (e.actorDistrict() != null && e.actorDistrict().equalsIgnoreCase(districtFilter)))
                .limit(max)
                .toList();
    }

    public boolean verifyIntegrity() {
        List<AuditEvent> list = new ArrayList<>(auditBuffer);
        Collections.reverse(list);

        String expectedPrev = "0000000000000000000000000000000000000000000000000000000000000000";
        for (AuditEvent e : list) {
            if (!e.previousHash().equals(expectedPrev)) {
                log.error("Audit integrity violation at event {}: expected prevHash {}, found {}", e.id(), expectedPrev, e.previousHash());
                return false;
            }
            String computed = calculateHash(e.id(), e.timestampUtc(), e.actorId(), e.action(), e.entityType(), e.entityId(), e.outcome(), e.previousHash());
            if (!e.currentHash().equals(computed)) {
                log.error("Audit integrity violation at event {}: computed currentHash {}, recorded {}", e.id(), computed, e.currentHash());
                return false;
            }
            expectedPrev = e.currentHash();
        }
        return true;
    }

    private String calculateHash(UUID id, Instant ts, String actor, String action, String entityType, String entityId, String outcome, String prevHash) {
        String data = id + "|" + ts.toEpochMilli() + "|" + actor + "|" + action + "|" + entityType + "|" + entityId + "|" + outcome + "|" + prevHash;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm missing", e);
        }
    }

    public int getBufferSize() {
        return auditBuffer.size();
    }
}
