package com.nirikshan.controller;

import com.nirikshan.dto.*;
import com.nirikshan.service.ProjectDossierService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller exposing project listing, master summaries, and comprehensive evidence dossier endpoints.
 * Enforces fail-closed geographical boundary checks on all endpoints.
 */
@RestController
@RequestMapping("/api/v1/projects")
@Tag(name = "Project Dossier", description = "MPLADS Project Master Data, Evidence Dossier, Financials & Audit Trails")
public class ProjectDossierController {

    private static final Logger log = LoggerFactory.getLogger(ProjectDossierController.class);

    private final ProjectDossierService dossierService;

    public ProjectDossierController(ProjectDossierService dossierService) {
        this.dossierService = dossierService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")
    @Operation(
            summary = "List and filter MPLADS projects with pagination",
            description = "Returns paginated project summaries with latest verification priority scores, " +
                    "automatically constrained to the caller's authorized geographical boundary."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Projects successfully listed"),
            @ApiResponse(responseCode = "401", description = "Unauthorized - authentication required"),
            @ApiResponse(responseCode = "403", description = "Forbidden - outside authorized jurisdiction"),
            @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<ProjectPageResponse<ProjectSummaryDto>> listProjects(
            @Parameter(description = "Zero-based page number (default: 0)")
            @RequestParam(name = "page", defaultValue = "0") int page,
            @Parameter(description = "Page size (default: 20, max: 100)")
            @RequestParam(name = "size", defaultValue = "20") int size,
            @Parameter(description = "Search term for workCode or project title")
            @RequestParam(name = "search", required = false) String search,
            @Parameter(description = "Filter by district (if permitted by caller jurisdiction)")
            @RequestParam(name = "district", required = false) String district,
            @Parameter(description = "Filter by state (if permitted by caller jurisdiction)")
            @RequestParam(name = "state", required = false) String state,
            @Parameter(description = "Filter by status (e.g. RECOMMENDED, SANCTIONED, IN_PROGRESS, COMPLETED)")
            @RequestParam(name = "status", required = false) String status,
            @Parameter(description = "Filter by work category (e.g. ROADS, DRINKING_WATER, EDUCATION)")
            @RequestParam(name = "workCategory", required = false) String workCategory,
            @Parameter(description = "Filter by risk level (HIGH, MODERATE, LOW, NOT_EVALUATED)")
            @RequestParam(name = "priorityLevel", required = false) String priorityLevel,
            Authentication authentication) {

        log.debug("Listing projects: page={}, size={}, search='{}', district='{}', state='{}', status='{}', priority='{}'",
                page, size, search, district, state, status, priorityLevel);

        ProjectPageResponse<ProjectSummaryDto> response = dossierService.listProjects(
                page, size, search, district, state, status, workCategory, priorityLevel, authentication
        );

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{projectId}")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAccessProject(authentication, #projectId)")
    @Operation(summary = "Get project master summary", description = "Returns administrative and financial overview of the project.")
    public ResponseEntity<ProjectMasterDto> getProjectMaster(
            @PathVariable("projectId") UUID projectId,
            Authentication authentication) {
        log.debug("Fetching project master: id={}", projectId);
        return ResponseEntity.ok(dossierService.getProjectMaster(projectId, authentication));
    }

    @GetMapping("/{projectId}/dossier")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAccessProject(authentication, #projectId)")
    @Operation(
            summary = "Get complete project dossier aggregate",
            description = "Aggregates project master, financial sanction orders, milestone bills, " +
                    "measurement books with entries, work orders with contractor profile, field inspections, " +
                    "photographic evidence, and latest AI assessment result."
    )
    public ResponseEntity<ProjectDossierDto> getProjectDossier(
            @PathVariable("projectId") UUID projectId,
            Authentication authentication) {
        log.info("Fetching complete dossier for project: id={}", projectId);
        return ResponseEntity.ok(dossierService.getProjectDossier(projectId, authentication));
    }

    @GetMapping("/{projectId}/financials")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAccessProject(authentication, #projectId)")
    @Operation(summary = "Get project financials and billing records")
    public ResponseEntity<ProjectFinancialsDto> getProjectFinancials(
            @PathVariable("projectId") UUID projectId,
            Authentication authentication) {
        return ResponseEntity.ok(dossierService.getProjectFinancials(projectId, authentication));
    }

    @GetMapping("/{projectId}/measurement-books")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAccessProject(authentication, #projectId)")
    @Operation(summary = "Get measurement books and entry folios")
    public ResponseEntity<List<MeasurementBookDto>> getProjectMeasurementBooks(
            @PathVariable("projectId") UUID projectId,
            Authentication authentication) {
        return ResponseEntity.ok(dossierService.getProjectMeasurementBooks(projectId, authentication));
    }

    @GetMapping("/{projectId}/bills")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAccessProject(authentication, #projectId)")
    @Operation(summary = "Get milestone bills and bill-to-MB item mappings")
    public ResponseEntity<List<MilestoneBillDto>> getProjectBills(
            @PathVariable("projectId") UUID projectId,
            Authentication authentication) {
        return ResponseEntity.ok(dossierService.getProjectBills(projectId, authentication));
    }

    @GetMapping("/{projectId}/work-orders")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAccessProject(authentication, #projectId)")
    @Operation(summary = "Get work orders and contractor details")
    public ResponseEntity<List<WorkOrderDto>> getProjectWorkOrders(
            @PathVariable("projectId") UUID projectId,
            Authentication authentication) {
        return ResponseEntity.ok(dossierService.getProjectWorkOrders(projectId, authentication));
    }

    @GetMapping("/{projectId}/inspections")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAccessProject(authentication, #projectId)")
    @Operation(summary = "Get field inspection reports and officer observations")
    public ResponseEntity<List<FieldInspectionDto>> getProjectInspections(
            @PathVariable("projectId") UUID projectId,
            Authentication authentication) {
        return ResponseEntity.ok(dossierService.getProjectInspections(projectId, authentication));
    }

    @GetMapping("/{projectId}/evidence")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAccessProject(authentication, #projectId)")
    @Operation(summary = "Get photographic evidence with EXIF metadata and immutable vault records")
    public ResponseEntity<ProjectEvidenceDto> getProjectEvidence(
            @PathVariable("projectId") UUID projectId,
            Authentication authentication) {
        return ResponseEntity.ok(dossierService.getProjectEvidence(projectId, authentication));
    }
}
