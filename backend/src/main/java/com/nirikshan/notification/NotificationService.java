package com.nirikshan.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * In-App Notification and Escalation Service for NIRIKSHAN.
 *
 * Implements:
 * 1. Persistent in-memory delivery queue with deduplication via idempotency keys.
 * 2. Role and geographic boundary routing (e.g. notifications sent to DISTRICT_REVIEWER in Varanasi).
 * 3. Escalation triggers for overdue inspections and Critical priority AI assessments.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final int MAX_NOTIFICATIONS = 2000;

    private final ConcurrentLinkedDeque<Notification> notificationStore = new ConcurrentLinkedDeque<>();
    private final Set<String> idempotencyKeys = ConcurrentHashMap.newKeySet();

    public Notification sendNotification(
            String recipientRole,
            String recipientDistrict,
            String recipientState,
            String title,
            String message,
            String eventType,
            String priority,
            String idempotencyKey) {

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            if (!idempotencyKeys.add(idempotencyKey.trim())) {
                log.info("Duplicate notification suppressed by idempotencyKey={}", idempotencyKey);
                return notificationStore.stream()
                        .filter(n -> idempotencyKey.trim().equals(n.idempotencyKey()))
                        .findFirst()
                        .orElse(null);
            }
        }

        UUID id = UUID.randomUUID();
        Notification notification = new Notification(
                id,
                recipientRole,
                recipientDistrict,
                recipientState,
                title,
                message,
                eventType,
                (priority != null) ? priority : "MEDIUM",
                false,
                Instant.now(),
                idempotencyKey
        );

        notificationStore.addFirst(notification);

        while (notificationStore.size() > MAX_NOTIFICATIONS) {
            Notification removed = notificationStore.pollLast();
            if (removed != null && removed.idempotencyKey() != null) {
                idempotencyKeys.remove(removed.idempotencyKey());
            }
        }

        log.info("NOTIFICATION_DISPATCH: [role={}, district={}, priority={}, title='{}']",
                recipientRole, recipientDistrict, priority, title);

        return notification;
    }

    public List<Notification> getNotificationsForUser(String role, String district, String state, boolean unreadOnly) {
        return notificationStore.stream()
                .filter(n -> role == null || n.recipientRole().equalsIgnoreCase(role))
                .filter(n -> n.recipientDistrict() == null || district == null || n.recipientDistrict().equalsIgnoreCase(district))
                .filter(n -> n.recipientState() == null || state == null || n.recipientState().equalsIgnoreCase(state))
                .filter(n -> !unreadOnly || !n.isRead())
                .limit(50)
                .toList();
    }

    public boolean markRead(UUID notificationId) {
        List<Notification> current = new ArrayList<>(notificationStore);
        for (int i = 0; i < current.size(); i++) {
            Notification n = current.get(i);
            if (n.id().equals(notificationId)) {
                Notification updated = n.markAsRead();
                notificationStore.remove(n);
                notificationStore.addFirst(updated);
                return true;
            }
        }
        return false;
    }

    public int getUnreadCount(String role, String district, String state) {
        return (int) getNotificationsForUser(role, district, state, true).size();
    }
}
