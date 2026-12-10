package com.nirikshan.audit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AuditServiceTest {

    private AuditService auditService;

    @BeforeEach
    void setUp() {
        auditService = new AuditService();
    }

    @Test
    @DisplayName("Record audit event should create valid event and update hash chain")
    void testRecordEvent() {
        AuditEvent event = auditService.recordEvent(
                "usr-admin",
                "ROLE_NIRIKSHAN_ADMIN",
                null,
                null,
                "ASSESS_PROJECT",
                "Project",
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                "SUCCESS",
                "Assessment completed"
        );

        assertNotNull(event.id());
        assertNotNull(event.timestampUtc());
        assertEquals("ASSESS_PROJECT", event.action());
        assertEquals("SUCCESS", event.outcome());
        assertNotNull(event.currentHash());
        assertEquals(64, event.currentHash().length()); // SHA-256 hex string length
        assertTrue(auditService.verifyIntegrity());
    }

    @Test
    @DisplayName("Multiple events maintain valid cryptographic hash chain")
    void testMultipleEventsHashChain() {
        for (int i = 0; i < 10; i++) {
            auditService.recordEvent(
                    "usr-" + i,
                    "ROLE_RISK_ANALYST",
                    "Varanasi",
                    "Uttar Pradesh",
                    "VIEW_DOSSIER",
                    "Project",
                    "proj-" + i,
                    UUID.randomUUID().toString(),
                    "SUCCESS",
                    "Dossier inspected"
            );
        }

        assertEquals(10, auditService.getBufferSize());
        assertTrue(auditService.verifyIntegrity());
    }

    @Test
    @DisplayName("Query filter respects action and district boundaries")
    void testQueryFilter() {
        auditService.recordEvent("user-1", "ROLE_DISTRICT_REVIEWER", "Varanasi", "Uttar Pradesh", "SUBMIT_INSPECTION", "Project", "p1", "c1", "SUCCESS", "");
        auditService.recordEvent("user-2", "ROLE_DISTRICT_REVIEWER", "Gorakhpur", "Uttar Pradesh", "SUBMIT_INSPECTION", "Project", "p2", "c2", "SUCCESS", "");
        auditService.recordEvent("user-3", "ROLE_DISTRICT_REVIEWER", "Varanasi", "Uttar Pradesh", "EXPORT_REPORT", "Project", "p3", "c3", "SUCCESS", "");

        List<AuditEvent> varanasiEvents = auditService.queryEvents(null, null, null, "Varanasi", 50);
        assertEquals(2, varanasiEvents.size());

        List<AuditEvent> exportEvents = auditService.queryEvents("EXPORT_REPORT", null, null, null, 50);
        assertEquals(1, exportEvents.size());
    }
}
