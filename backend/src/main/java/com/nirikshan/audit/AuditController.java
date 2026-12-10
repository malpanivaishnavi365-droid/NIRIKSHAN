package com.nirikshan.audit;

import com.nirikshan.security.ProjectSecurityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * REST endpoint for accessing audit logs.
 *
 * Restricted strictly to authenticated NIRIKSHAN_ADMIN and RISK_ANALYST.
 * Enforces geographic jurisdiction so analysts can inspect only audit events
 * corresponding to their authorized state (or nationwide if entitled).
 */
@RestController
@RequestMapping("/audit")
public class AuditController {

    private final AuditService auditService;
    private final ProjectSecurityService projectSecurityService;

    @Autowired
    public AuditController(AuditService auditService, ProjectSecurityService projectSecurityService) {
        this.auditService = auditService;
        this.projectSecurityService = projectSecurityService;
    }

    @GetMapping("/events")
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST')")
    public ResponseEntity<Map<String, Object>> getAuditEvents(
            Authentication authentication,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String actorId,
            @RequestParam(defaultValue = "50") int limit) {

        ProjectSecurityService.UserGeographicScope scope = projectSecurityService.resolveCallerScope(authentication);
        if (!scope.isAuthorized()) {
            throw new AccessDeniedException("Caller lacks required geographic authorization to view audit events.");
        }

        String stateFilter = scope.isNationwide() ? null : scope.state();
        String districtFilter = scope.isNationwide() ? null : scope.district();

        List<AuditEvent> events = auditService.queryEvents(action, actorId, stateFilter, districtFilter, limit);
        boolean chainValid = auditService.verifyIntegrity();

        return ResponseEntity.ok(Map.of(
                "totalRetrieved", events.size(),
                "integrityVerified", chainValid,
                "scope", Map.of(
                        "isNationwide", scope.isNationwide(),
                        "state", scope.state() != null ? scope.state() : "ALL",
                        "district", scope.district() != null ? scope.district() : "ALL"
                ),
                "events", events
        ));
    }
}
