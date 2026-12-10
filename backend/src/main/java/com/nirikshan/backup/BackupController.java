package com.nirikshan.backup;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Controller for Disaster Recovery and Backup Manifest readiness.
 * Restricted strictly to NIRIKSHAN_ADMIN.
 */
@RestController
@RequestMapping("/backup")
public class BackupController {

    private final BackupManifestService manifestService;

    @Autowired
    public BackupController(BackupManifestService manifestService) {
        this.manifestService = manifestService;
    }

    @PostMapping("/manifest")
    @PreAuthorize("hasRole('NIRIKSHAN_ADMIN')")
    public ResponseEntity<BackupManifest> generateManifest() {
        BackupManifest manifest = manifestService.generateManifest("production-candidate", "V2.0", Map.of(
                "projects", 45L,
                "sanction_orders", 45L,
                "milestone_bills", 80L,
                "measurement_books", 45L,
                "project_risk_assessments", 45L
        ));
        return ResponseEntity.ok(manifest);
    }

    @GetMapping("/dry-run-restore")
    @PreAuthorize("hasRole('NIRIKSHAN_ADMIN')")
    public ResponseEntity<BackupManifestService.RestoreValidationResult> validateDryRun() {
        BackupManifest sample = manifestService.generateManifest("dry-run-test", "V2.0", Map.of());
        BackupManifestService.RestoreValidationResult result = manifestService.validateDryRunRestore(sample);
        return ResponseEntity.ok(result);
    }
}
