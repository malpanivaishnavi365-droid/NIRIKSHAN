package com.nirikshan.evidence;

import org.springframework.stereotype.Service;

/**
 * Default offline implementation of AntivirusScanner.
 * Truthfully reports NOT_CONFIGURED in offline evaluation environments.
 */
@Service
public class MockAntivirusScanner implements AntivirusScanner {

    @Override
    public ScanResult scan(byte[] fileBytes, String filename) {
        // Truthful reporting: No operational antivirus daemon is provisioned in the local environment.
        return new ScanResult(
                ScanStatus.NOT_CONFIGURED,
                "NIRIKSHAN-Offline-ScanBoundary",
                null,
                "Antivirus scanning boundary configured; external scanner engine awaiting Phase 5 deployment"
        );
    }
}
