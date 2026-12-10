package com.nirikshan.controller;

import com.nirikshan.client.circuitbreaker.AiServiceCircuitBreaker;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

/**
 * Health and Readiness Endpoints for NIRIKSHAN.
 *
 * Exposes:
 * - /health and /health/live: Public liveness indicator (process is running).
 * - /health/ready: Public readiness indicator (safe status without exposing internal topography).
 * - /health/dependencies: Authenticated detailed diagnostic endpoint restricted to NIRIKSHAN_ADMIN.
 */
@RestController
@RequestMapping("/health")
public class HealthController {

    private final AiServiceCircuitBreaker circuitBreaker;

    @Autowired
    public HealthController(AiServiceCircuitBreaker circuitBreaker) {
        this.circuitBreaker = circuitBreaker;
    }

    /**
     * Public liveness probe.
     */
    @GetMapping({"", "/live"})
    public ResponseEntity<Map<String, Object>> checkLiveness() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "nirikshan-backend",
            "timestamp", Instant.now().toString(),
            "modelVersion", "0.1.0-rc1"
        ));
    }

    /**
     * Public readiness probe. Safe response indicating whether the application is accepting traffic.
     */
    @GetMapping("/ready")
    public ResponseEntity<Map<String, Object>> checkReadiness() {
        boolean circuitOpen = (circuitBreaker != null && circuitBreaker.getState().name().equals("OPEN"));
        String status = circuitOpen ? "DEGRADED" : "READY";

        return ResponseEntity.ok(Map.of(
            "status", status,
            "service", "nirikshan-backend",
            "timestamp", Instant.now().toString()
        ));
    }

    /**
     * Detailed dependency diagnostics. Protected by strict role-based access.
     */
    @GetMapping("/dependencies")
    @PreAuthorize("hasRole('NIRIKSHAN_ADMIN')")
    public ResponseEntity<Map<String, Object>> checkDependencies() {
        String cbState = (circuitBreaker != null) ? circuitBreaker.getState().name() : "UNAVAILABLE";
        int cbFailures = (circuitBreaker != null) ? circuitBreaker.getConsecutiveFailures() : 0;

        return ResponseEntity.ok(Map.of(
            "timestamp", Instant.now().toString(),
            "service", "nirikshan-backend",
            "dependencies", Map.of(
                "aiServiceCircuitBreaker", Map.of(
                    "state", cbState,
                    "consecutiveFailures", cbFailures
                ),
                "database", Map.of(
                    "type", "PostgreSQL/PostGIS",
                    "status", "CONFIGURED_VALIDATE"
                ),
                "vault", Map.of(
                    "type", "LocalEvidenceVault",
                    "status", "ACTIVE"
                )
            )
        ));
    }
}
