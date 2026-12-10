package com.nirikshan.citizen.controller;

import com.nirikshan.citizen.dto.CitizenDtos.*;
import com.nirikshan.citizen.service.JanAavashyaktaService;
import com.nirikshan.citizen.service.PublicRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Public endpoints for Jan Aavashyakta (Citizen Development Request Board).
 * Strictly separated from Citizen Ground Observations and official sanctions.
 */
@RestController
@RequestMapping("/public/requests")
public class JanAavashyaktaController {

    private final JanAavashyaktaService service;
    private final PublicRateLimiter rateLimiter;

    public JanAavashyaktaController(JanAavashyaktaService service, PublicRateLimiter rateLimiter) {
        this.service = service;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping
    public ResponseEntity<CitizenRequestCreationResponse> createRequest(
            @Valid @RequestBody CreateCitizenRequestDto dto,
            HttpServletRequest request) {
        String key = "req-create:" + clientIp(request);
        if (!rateLimiter.tryAcquire(key, 10, 300)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createRequest(dto));
    }

    @GetMapping
    public ResponseEntity<Page<PublicRequestDto>> listPublicApproved(
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(service.listPublicApproved(district, category, status, page, size));
    }

    @GetMapping("/track/{referenceId}")
    public ResponseEntity<PublicRequestDto> trackRequest(
            @PathVariable String referenceId,
            @RequestHeader(value = "X-Tracking-Token", required = false) String headerToken,
            @RequestParam(value = "token", required = false) String queryToken) {
        String token = headerToken != null && !headerToken.isBlank() ? headerToken : queryToken;
        return ResponseEntity.ok(service.trackRequest(referenceId, token));
    }

    @PostMapping("/{referenceId}/support")
    public ResponseEntity<SupportResponseDto> supportRequest(
            @PathVariable String referenceId,
            @RequestBody(required = false) SupportRequestPayload payload,
            HttpServletRequest request) {
        String ip = clientIp(request);
        if (!rateLimiter.tryAcquire("req-support:" + ip, 30, 300)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        String key = (payload != null && payload.supporterKey() != null && !payload.supporterKey().isBlank())
                ? payload.supporterKey().trim()
                : ip + ":" + (request.getHeader("User-Agent") != null ? request.getHeader("User-Agent") : "unknown");
        return ResponseEntity.ok(service.supportRequest(referenceId, key));
    }

    @PostMapping("/{requestId}/attachments")
    public ResponseEntity<PublicAttachmentDto> uploadAttachment(
            @PathVariable UUID requestId,
            @RequestParam(defaultValue = "DOCUMENT") String attachmentType,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) {
        if (!rateLimiter.tryAcquire("req-attach:" + clientIp(request), 20, 300)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(service.uploadAttachment(requestId, attachmentType, file));
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }
}
