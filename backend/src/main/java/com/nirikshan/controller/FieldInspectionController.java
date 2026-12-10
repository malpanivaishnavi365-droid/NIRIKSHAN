package com.nirikshan.controller;

import com.nirikshan.inspection.FieldInspectionService;
import com.nirikshan.inspection.FieldInspectionSubmissionDto;
import com.nirikshan.security.ProjectSecurityService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * REST Endpoint for submitting field inspections from mobile/offline clients.
 */
@RestController
@RequestMapping("/inspections")
public class FieldInspectionController {

    private final FieldInspectionService inspectionService;
    private final ProjectSecurityService projectSecurityService;

    @Autowired
    public FieldInspectionController(FieldInspectionService inspectionService, ProjectSecurityService projectSecurityService) {
        this.inspectionService = inspectionService;
        this.projectSecurityService = projectSecurityService;
    }

    @PostMapping("/submit")
    @PreAuthorize("hasAnyRole('FIELD_INSPECTOR', 'DISTRICT_REVIEWER')")
    public ResponseEntity<FieldInspectionService.SubmissionResult> submitInspection(
            Authentication authentication,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationIdHeader,
            @Valid @RequestBody FieldInspectionSubmissionDto dto) {

        ProjectSecurityService.UserGeographicScope scope = projectSecurityService.resolveCallerScope(authentication);

        String correlationId = (correlationIdHeader != null && !correlationIdHeader.isBlank())
                ? correlationIdHeader.trim()
                : UUID.randomUUID().toString();

        FieldInspectionService.SubmissionResult result = inspectionService.processInspectionSubmission(
                dto,
                authentication.getName(),
                scope.district(),
                scope.state(),
                correlationId
        );

        return ResponseEntity.ok(result);
    }
}
