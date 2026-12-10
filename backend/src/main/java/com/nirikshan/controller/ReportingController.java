package com.nirikshan.controller;

import com.nirikshan.dto.ProjectPageResponse;
import com.nirikshan.dto.ProjectSummaryDto;
import com.nirikshan.reporting.ReportingService;
import com.nirikshan.security.ProjectSecurityService;
import com.nirikshan.service.ProjectDossierService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Controller for controlled reporting and data exports.
 * Restricted to authenticated officials with strict geographic scoping.
 */
@RestController
@RequestMapping("/reports")
public class ReportingController {

    private final ReportingService reportingService;
    private final ProjectDossierService projectDossierService;
    private final ProjectSecurityService projectSecurityService;

    @Autowired
    public ReportingController(
            ReportingService reportingService,
            ProjectDossierService projectDossierService,
            ProjectSecurityService projectSecurityService) {
        this.reportingService = reportingService;
        this.projectDossierService = projectDossierService;
        this.projectSecurityService = projectSecurityService;
    }

    @GetMapping(value = "/projects/csv", produces = "text/csv")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")
    public ResponseEntity<byte[]> exportProjectsCsv(
            Authentication authentication,
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationIdHeader) {

        ProjectSecurityService.UserGeographicScope scope = projectSecurityService.resolveCallerScope(authentication);

        String correlationId = (correlationIdHeader != null && !correlationIdHeader.isBlank())
                ? correlationIdHeader.trim()
                : UUID.randomUUID().toString();

        ProjectPageResponse<ProjectSummaryDto> page = projectDossierService.listProjects(
                0, 500, null, null, null, null, null, null, authentication
        );

        List<ProjectSummaryDto> dtos = page.content();

        byte[] csvBytes = reportingService.generateProjectSummaryCsv(
                dtos,
                authentication.getName(),
                scope.primaryRole(),
                correlationId
        );

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=nirikshan_projects_export.csv")
                .header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                .body(csvBytes);
    }
}
