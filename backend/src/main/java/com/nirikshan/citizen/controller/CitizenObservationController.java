package com.nirikshan.citizen.controller;

import com.nirikshan.citizen.dto.CitizenDtos.*;
import com.nirikshan.citizen.service.CitizenObservationService;
import com.nirikshan.citizen.service.PublicRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Public endpoints for Citizen Ground Observations on existing MPLADS works.
 * Strictly separate from Jan Aavashyakta development requests.
 */
@RestController
@RequestMapping("/public/observations")
public class CitizenObservationController {

    private final CitizenObservationService service;
    private final PublicRateLimiter rateLimiter;

    public CitizenObservationController(CitizenObservationService service, PublicRateLimiter rateLimiter) {
        this.service = service;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping
    public ResponseEntity<ObservationCreationResponse> submitObservation(
            @Valid @RequestBody CreateCitizenObservationDto dto,
            HttpServletRequest request) {
        if (!rateLimiter.tryAcquire("obs-create:" + clientIp(request), 10, 300)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(service.submitObservation(dto));
    }

    @GetMapping("/track/{referenceId}")
    public ResponseEntity<ObservationTrackingDto> trackObservation(@PathVariable String referenceId) {
        return ResponseEntity.ok(service.trackObservation(referenceId));
    }

    @PostMapping("/{observationId}/attachments")
    public ResponseEntity<PublicAttachmentDto> uploadAttachment(
            @PathVariable UUID observationId,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) {
        if (!rateLimiter.tryAcquire("obs-attach:" + clientIp(request), 20, 300)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(service.uploadAttachment(observationId, file));
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
