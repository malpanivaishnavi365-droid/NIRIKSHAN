package com.nirikshan.controller;

import com.nirikshan.dto.AnalyticsSummaryDto;
import com.nirikshan.dto.DistrictAnalyticsDto;
import com.nirikshan.service.ProjectDossierService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics", description = "System-wide and District-scoped Verification Priority & Expenditure Analytics")
public class AnalyticsController {

    private final ProjectDossierService dossierService;

    public AnalyticsController(ProjectDossierService dossierService) {
        this.dossierService = dossierService;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")
    @Operation(summary = "Get high-level analytics summary", description = "Returns portfolio metrics, risk distribution, data completeness indicators and district summaries.")
    public ResponseEntity<AnalyticsSummaryDto> getSummary(Authentication authentication) {
        return ResponseEntity.ok(dossierService.getAnalyticsSummary(authentication));
    }

    @GetMapping("/districts")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")
    @Operation(summary = "Get district-level risk breakdown", description = "Returns district comparison table strictly within the caller's geographical entitlement.")
    public ResponseEntity<List<DistrictAnalyticsDto>> getDistricts(Authentication authentication) {
        AnalyticsSummaryDto summary = dossierService.getAnalyticsSummary(authentication);
        return ResponseEntity.ok(summary.districts());
    }
}
