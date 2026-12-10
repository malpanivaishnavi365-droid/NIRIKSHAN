package com.nirikshan.agentic.controller;

import com.nirikshan.agentic.entity.CitizenDisputeRecord;
import com.nirikshan.agentic.service.AgenticGovernanceService;
import com.nirikshan.agentic.service.AgenticGovernanceService.DisputeCreateDto;
import com.nirikshan.agentic.service.AgenticGovernanceService.SanitizedTraceDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Public endpoints for citizen dispute reopening and sanitized agent observability traces.
 * Strictly excludes PII, auth tokens, and internal VPS/DCI data.
 */
@RestController
@RequestMapping("/public/agentic")
public class PublicAgenticController {

    private final AgenticGovernanceService service;

    public PublicAgenticController(AgenticGovernanceService service) {
        this.service = service;
    }

    @PostMapping("/disputes")
    public ResponseEntity<CitizenDisputeRecord> submitDispute(@Valid @RequestBody DisputeCreateDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.submitDisputeAndReopen(dto));
    }

    @GetMapping("/observability")
    public ResponseEntity<Map<String, List<SanitizedTraceDto>>> getSanitizedObservability(
            @RequestParam(defaultValue = "30") int limit) {
        return ResponseEntity.ok(Map.of("traces", service.getSanitizedObservabilityTraces(limit)));
    }
}
