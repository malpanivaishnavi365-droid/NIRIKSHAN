package com.nirikshan.audit;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable audit log record for critical government evidence-intelligence actions.
 * Contains actor metadata, action type, entity references, request correlation ID,
 * and a cryptographic hash link for tamper-evident chaining.
 */
public record AuditEvent(
        UUID id,
        Instant timestampUtc,
        String actorId,
        String actorRole,
        String actorDistrict,
        String actorState,
        String action,
        String entityType,
        String entityId,
        String correlationId,
        String outcome,
        String details,
        String previousHash,
        String currentHash
) {
    public static final String OUTCOME_SUCCESS = "SUCCESS";
    public static final String OUTCOME_DENIED = "DENIED";
    public static final String OUTCOME_FAILURE = "FAILURE";
}
