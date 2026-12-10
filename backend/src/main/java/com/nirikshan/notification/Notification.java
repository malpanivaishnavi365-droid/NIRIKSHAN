package com.nirikshan.notification;

import java.time.Instant;
import java.util.UUID;

/**
 * Notification record for in-app alert delivery and escalation workflows.
 */
public record Notification(
        UUID id,
        String recipientRole,
        String recipientDistrict,
        String recipientState,
        String title,
        String message,
        String eventType,
        String priority, // LOW, MEDIUM, HIGH, CRITICAL
        boolean isRead,
        Instant createdAtUtc,
        String idempotencyKey
) {
    public Notification markAsRead() {
        return new Notification(
                id, recipientRole, recipientDistrict, recipientState, title, message, eventType, priority, true, createdAtUtc, idempotencyKey
        );
    }
}
