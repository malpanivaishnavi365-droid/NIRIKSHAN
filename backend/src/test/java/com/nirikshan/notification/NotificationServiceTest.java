package com.nirikshan.notification;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NotificationServiceTest {

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService();
    }

    @Test
    @DisplayName("Sending notification creates record and dispatches correctly")
    void testSendNotification() {
        Notification n = notificationService.sendNotification(
                "ROLE_DISTRICT_REVIEWER",
                "Varanasi",
                "Uttar Pradesh",
                "Action Required",
                "High priority verification recommended",
                "ASSESSMENT_ALERT",
                "HIGH",
                "key-001"
        );

        assertNotNull(n.id());
        assertFalse(n.isRead());
        assertEquals("Action Required", n.title());

        List<Notification> list = notificationService.getNotificationsForUser(
                "ROLE_DISTRICT_REVIEWER", "Varanasi", "Uttar Pradesh", false
        );
        assertEquals(1, list.size());
    }

    @Test
    @DisplayName("Duplicate notifications with identical idempotencyKey are suppressed")
    void testDuplicateSuppressedByIdempotencyKey() {
        notificationService.sendNotification("ROLE_DISTRICT_REVIEWER", "Varanasi", "UP", "T1", "M1", "TYPE", "MED", "idem-unique-1");
        notificationService.sendNotification("ROLE_DISTRICT_REVIEWER", "Varanasi", "UP", "T1-dup", "M1-dup", "TYPE", "MED", "idem-unique-1");

        List<Notification> list = notificationService.getNotificationsForUser("ROLE_DISTRICT_REVIEWER", "Varanasi", "UP", false);
        assertEquals(1, list.size());
    }

    @Test
    @DisplayName("Marking notification as read updates status and unread count")
    void testMarkAsRead() {
        Notification n = notificationService.sendNotification("ROLE_RISK_ANALYST", null, "UP", "T", "M", "E", "LOW", "key-read-1");
        assertEquals(1, notificationService.getUnreadCount("ROLE_RISK_ANALYST", null, "UP"));

        boolean success = notificationService.markRead(n.id());
        assertTrue(success);
        assertEquals(0, notificationService.getUnreadCount("ROLE_RISK_ANALYST", null, "UP"));
    }
}
