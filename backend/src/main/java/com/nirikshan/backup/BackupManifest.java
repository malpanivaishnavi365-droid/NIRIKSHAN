package com.nirikshan.backup;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Manifest record defining the composition, checksums, and schema state
 * of a NIRIKSHAN database and evidence backup.
 */
public record BackupManifest(
        UUID backupId,
        Instant createdAtUtc,
        String environment,
        String schemaVersion,
        List<String> includedTables,
        long totalRecordCount,
        Map<String, String> tableChecksums,
        String overallSha256,
        String status,
        String verificationNotes
) {
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_VERIFIED = "VERIFIED";
    public static final String STATUS_FAILED = "FAILED";
}
