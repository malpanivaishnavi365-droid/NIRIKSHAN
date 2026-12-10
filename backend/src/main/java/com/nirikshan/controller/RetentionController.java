package com.nirikshan.controller;

import com.nirikshan.retention.DataRetentionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controller for Data Retention dry-run assessment and administrative holds.
 * Restricted strictly to NIRIKSHAN_ADMIN.
 */
@RestController
@RequestMapping("/retention")
public class RetentionController {

    private final DataRetentionService retentionService;

    @Autowired
    public RetentionController(DataRetentionService retentionService) {
        this.retentionService = retentionService;
    }

    @GetMapping("/dry-run")
    @PreAuthorize("hasRole('NIRIKSHAN_ADMIN')")
    public ResponseEntity<DataRetentionService.RetentionDryRunReport> getRetentionDryRun() {
        DataRetentionService.RetentionDryRunReport report = retentionService.executeDryRunAssessment();
        return ResponseEntity.ok(report);
    }

    @PostMapping("/holds/{projectId}")
    @PreAuthorize("hasRole('NIRIKSHAN_ADMIN')")
    public ResponseEntity<Map<String, Object>> toggleHold(
            @PathVariable String projectId,
            @RequestParam boolean active) {
        retentionService.setAdministrativeHold(projectId, active);
        return ResponseEntity.ok(Map.of(
                "projectId", projectId,
                "administrativeHoldActive", active
        ));
    }
}
