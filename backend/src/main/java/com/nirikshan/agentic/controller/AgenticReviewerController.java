package com.nirikshan.agentic.controller;

import com.nirikshan.agentic.entity.CitizenDisputeRecord;
import com.nirikshan.agentic.entity.PolicyEvaluationRecord;
import com.nirikshan.agentic.entity.SlaPredictionRecord;
import com.nirikshan.agentic.service.AgenticGovernanceService;
import com.nirikshan.agentic.service.AgenticGovernanceService.PolicyCheckInput;
import com.nirikshan.agentic.service.AgenticGovernanceService.SlaCheckInput;
import com.nirikshan.security.ProjectSecurityService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Authenticated, jurisdiction-enforced endpoints for Agentic Policy Gate,
 * SLA Prediction & Escalation, and Reopened Citizen Disputes.
 */
@RestController
@RequestMapping("/reviewer/agentic")
@PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER')")
public class AgenticReviewerController {

    private final AgenticGovernanceService service;
    private final ProjectSecurityService projectSecurityService;

    public AgenticReviewerController(AgenticGovernanceService service, ProjectSecurityService projectSecurityService) {
        this.service = service;
        this.projectSecurityService = projectSecurityService;
    }

    @GetMapping("/disputes")
    public ResponseEntity<List<CitizenDisputeRecord>> listDisputes(Authentication authentication) {
        ProjectSecurityService.UserGeographicScope scope = projectSecurityService.resolveCallerScope(authentication);
        return ResponseEntity.ok(service.listDisputesForReviewer(scope));
    }

    @PostMapping("/policy-evaluate")
    public ResponseEntity<PolicyEvaluationRecord> evaluatePolicy(
            Authentication authentication,
            @Valid @RequestBody PolicyCheckInput input) {
        ProjectSecurityService.UserGeographicScope scope = projectSecurityService.resolveCallerScope(authentication);
        return ResponseEntity.ok(service.evaluateAndPersistPolicy(scope, authentication.getName(), input));
    }

    @PostMapping("/sla")
    public ResponseEntity<SlaPredictionRecord> evaluateSla(
            Authentication authentication,
            @Valid @RequestBody SlaCheckInput input) {
        ProjectSecurityService.UserGeographicScope scope = projectSecurityService.resolveCallerScope(authentication);
        return ResponseEntity.ok(service.evaluateAndPersistSla(scope, input));
    }

    @GetMapping("/department-leaderboard")
    public ResponseEntity<List<AgenticGovernanceService.DepartmentLeaderboardEntry>> departmentLeaderboard(
            Authentication authentication) {
        ProjectSecurityService.UserGeographicScope scope = projectSecurityService.resolveCallerScope(authentication);
        return ResponseEntity.ok(service.getDepartmentLeaderboard(scope));
    }
}
