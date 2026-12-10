package com.nirikshan.evidence;

/**
 * Interface representing the antivirus and malware scanning boundary.
 *
 * POLICY RULE: Unscanned files are never marked CLEAN. In the absence of an operational
 * scanning daemon (e.g. ClamAV), status remains NOT_CONFIGURED or PENDING.
 */
public interface AntivirusScanner {

    enum ScanStatus {
        CLEAN,
        INFECTED,
        PENDING,
        NOT_CONFIGURED,
        SCAN_FAILED
    }

    record ScanResult(
            ScanStatus status,
            String scannerEngine,
            String virusSignature,
            String details
    ) {}

    /**
     * Inspects a file's byte stream.
     */
    ScanResult scan(byte[] fileBytes, String filename);
}
