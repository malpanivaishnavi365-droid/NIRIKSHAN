package com.nirikshan.evidence;

import java.time.Instant;
import java.util.UUID;

/**
 * Immutable metadata tracking for stored evidence records.
 */
public record EvidenceMetadata(
        UUID evidenceId,
        UUID projectId,
        String originalFilename,
        String storagePath,
        String mimeType,
        long sizeBytes,
        String sha256Digest,
        AntivirusScanner.ScanStatus scanStatus,
        int version,
        String uploadedByActorId,
        Instant uploadedAtUtc
) {}
