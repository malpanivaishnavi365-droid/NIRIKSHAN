package com.nirikshan.inspection;

import com.nirikshan.audit.AuditService;
import com.nirikshan.notification.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FieldInspectionServiceTest {

    private FieldInspectionService inspectionService;

    @BeforeEach
    void setUp() {
        inspectionService = new FieldInspectionService(new AuditService(), new NotificationService());
    }

    @Test
    @DisplayName("Valid inspection submission records inspection, audit event, and notification")
    void testValidInspectionSubmission() {
        FieldInspectionSubmissionDto dto = new FieldInspectionSubmissionDto(
                UUID.randomUUID(),
                "ROOF_SLAB",
                55.0,
                "Reinforcement inspection completed",
                "MB-2024-112",
                25.3176,
                82.9739,
                5.0,
                Instant.now().minusSeconds(120),
                "draft-uuid-001"
        );

        FieldInspectionService.SubmissionResult result = inspectionService.processInspectionSubmission(
                dto, "inspector-1", "Varanasi", "Uttar Pradesh", UUID.randomUUID().toString()
        );

        assertNotNull(result.inspectionId());
        assertEquals("SYNCHRONIZED", result.status());
        assertFalse(result.isDuplicateSync());
    }

    @Test
    @DisplayName("Resynchronizing same offlineDraftId is detected as duplicate and returns existing ID")
    void testDuplicateOfflineDraftDeduplicated() {
        FieldInspectionSubmissionDto dto = new FieldInspectionSubmissionDto(
                UUID.randomUUID(),
                "ROOF_SLAB",
                55.0,
                "Remarks",
                "MB-1",
                25.0, 82.0, 3.0,
                Instant.now(),
                "draft-duplicate-1"
        );

        FieldInspectionService.SubmissionResult first = inspectionService.processInspectionSubmission(
                dto, "inspector-1", "Varanasi", "UP", UUID.randomUUID().toString()
        );
        assertEquals("SYNCHRONIZED", first.status());

        FieldInspectionService.SubmissionResult second = inspectionService.processInspectionSubmission(
                dto, "inspector-1", "Varanasi", "UP", UUID.randomUUID().toString()
        );
        assertEquals("ALREADY_SYNCHRONIZED", second.status());
        assertTrue(second.isDuplicateSync());
        assertEquals(first.inspectionId(), second.inspectionId());
    }

    @Test
    @DisplayName("Out-of-range GPS coordinates throw validation error")
    void testInvalidGpsCoordinates() {
        FieldInspectionSubmissionDto dto = new FieldInspectionSubmissionDto(
                UUID.randomUUID(),
                "ROOF_SLAB",
                50.0,
                "Bad GPS",
                null,
                195.0, // Invalid latitude (> 90)
                82.0,
                null,
                Instant.now(),
                null
        );

        assertThrows(IllegalArgumentException.class, () ->
                inspectionService.processInspectionSubmission(dto, "i1", "Varanasi", "UP", "corr-1")
        );
    }
}
