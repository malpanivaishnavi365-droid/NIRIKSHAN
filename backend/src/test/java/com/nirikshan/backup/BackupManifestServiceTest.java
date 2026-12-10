package com.nirikshan.backup;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BackupManifestServiceTest {

    private BackupManifestService manifestService;

    @BeforeEach
    void setUp() {
        manifestService = new BackupManifestService();
    }

    @Test
    @DisplayName("Generate manifest produces complete table coverage and valid checksums")
    void testGenerateManifest() {
        Map<String, Long> counts = Map.of(
                "projects", 45L,
                "sanction_orders", 45L,
                "milestone_bills", 80L
        );

        BackupManifest manifest = manifestService.generateManifest("test-env", "V2.0", counts);

        assertNotNull(manifest.backupId());
        assertEquals("test-env", manifest.environment());
        assertEquals("V2.0", manifest.schemaVersion());
        assertEquals(15, manifest.includedTables().size());
        assertEquals(170L, manifest.totalRecordCount());
        assertTrue(manifestService.verifyManifest(manifest));
    }

    @Test
    @DisplayName("Dry-run restore validation confirms topological dependency order")
    void testDryRunRestoreValidation() {
        BackupManifest manifest = manifestService.generateManifest("test-env", "V2.0", Map.of());
        BackupManifestService.RestoreValidationResult result = manifestService.validateDryRunRestore(manifest);

        assertTrue(result.isCompatible());
        assertFalse(result.validationChecks().isEmpty());
        assertTrue(result.recoveryOrderExplanation().toLowerCase().contains("topological dependency"));
    }
}
