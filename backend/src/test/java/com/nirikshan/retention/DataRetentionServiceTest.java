package com.nirikshan.retention;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DataRetentionServiceTest {

    private DataRetentionService retentionService;

    @BeforeEach
    void setUp() {
        retentionService = new DataRetentionService();
    }

    @Test
    @DisplayName("Dry-run assessment strictly produces 0 deleted records")
    void testDryRunZeroDeletions() {
        DataRetentionService.RetentionDryRunReport report = retentionService.executeDryRunAssessment();

        assertNotNull(report.evaluatedAtUtc());
        assertEquals(0, report.recordsDeleted());
        assertFalse(report.activePolicies().isEmpty());
        assertTrue(report.disclaimer().contains("DRY-RUN ONLY"));
    }

    @Test
    @DisplayName("Setting administrative hold protects project from archival")
    void testAdministrativeHold() {
        String projId = "proj-court-case-101";
        assertFalse(retentionService.isUnderAdministrativeHold(projId));

        retentionService.setAdministrativeHold(projId, true);
        assertTrue(retentionService.isUnderAdministrativeHold(projId));

        DataRetentionService.RetentionDryRunReport report = retentionService.executeDryRunAssessment();
        assertEquals(1, report.projectsUnderLegalHold());

        retentionService.setAdministrativeHold(projId, false);
        assertFalse(retentionService.isUnderAdministrativeHold(projId));
    }
}
