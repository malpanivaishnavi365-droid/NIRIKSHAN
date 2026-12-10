package com.nirikshan.controller;

import com.nirikshan.dto.ContractorDetailDto;
import com.nirikshan.service.ProjectDossierService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/contractors")
@Tag(name = "Contractor Profile", description = "Contractor Registry, Performance History & Risk Indicators")
public class ContractorController {

    private final ProjectDossierService dossierService;

    public ContractorController(ProjectDossierService dossierService) {
        this.dossierService = dossierService;
    }

    @GetMapping("/{contractorId}")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")
    @Operation(summary = "Get contractor profile, active project count and past performance observations")
    public ResponseEntity<ContractorDetailDto> getContractor(
            @PathVariable("contractorId") UUID contractorId,
            Authentication authentication) {
        return ResponseEntity.ok(dossierService.getContractorDetail(contractorId, authentication));
    }
}
