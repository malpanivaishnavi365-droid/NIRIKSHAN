package com.nirikshan.controller;

import com.nirikshan.client.dto.AssessmentTriggerRequest;
import com.nirikshan.client.dto.HistoricalAssessmentResponse;
import com.nirikshan.client.dto.ProjectAssessmentResponse;
import com.nirikshan.service.ProjectAssessmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * REST controller exposing project assessment endpoints.
 *
 * Dispatches assessment orchestration through ProjectAssessmentService,
 * which enforces read-only data preparation, out-of-transaction AI invocation,
 * and isolated write-transaction persistence.
 */
@RestController
@RequestMapping("/api/v1/projects")
@Tag(name = "Assessment", description = "MPLADS Project Verification Risk Assessment & AI Decision Support API")
public class ProjectAssessmentController {

    private static final Logger log = LoggerFactory.getLogger(ProjectAssessmentController.class);
    private static final String DEFAULT_TRIGGER_TYPE = "MANUAL_ASSESSMENT";

    private final ProjectAssessmentService projectAssessmentService;

    public ProjectAssessmentController(ProjectAssessmentService projectAssessmentService) {
        this.projectAssessmentService = projectAssessmentService;
    }

    /**
     * Executes multi-engine verification risk assessment for an existing MPLADS project.
     *
     * @param projectId The unique project identifier (UUID)
     * @param request Optional request body containing triggerType or correlationId
     * @param correlationIdHeader Optional correlation ID provided via X-Correlation-ID header
     * @return Completed ProjectAssessmentResponse with assessment summary and engine results
     */
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAssessProject(authentication, #projectId)")
    @PostMapping("/{projectId}/assessments")
    @Operation(
        summary = "Trigger multi-engine verification risk assessment for an MPLADS project",
        description = "Retrieves project domain evidence, synchronously calls the NIRIKSHAN AI microservice, " +
                      "persists the assessment and engine results, and returns the typed assessment response."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Assessment successfully executed and persisted",
                     content = @Content(schema = @Schema(implementation = ProjectAssessmentResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid project UUID or malformed request payload"),
        @ApiResponse(responseCode = "401", description = "Unauthorized - authentication required"),
        @ApiResponse(responseCode = "403", description = "Forbidden - insufficient role permission"),
        @ApiResponse(responseCode = "404", description = "Project not found with the specified UUID"),
        @ApiResponse(responseCode = "502", description = "AI microservice returned an invalid or failed response"),
        @ApiResponse(responseCode = "503", description = "AI microservice is unreachable or timed out"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<ProjectAssessmentResponse> assessProject(
            @Parameter(description = "UUID of the project to assess", required = true)
            @PathVariable("projectId") UUID projectId,
            @Parameter(description = "Optional assessment trigger parameters")
            @RequestBody(required = false) AssessmentTriggerRequest request,
            @Parameter(description = "Optional correlation identifier for distributed tracing")
            @RequestHeader(value = "X-Correlation-ID", required = false) String correlationIdHeader,
            Authentication authentication) {

        UUID correlationId = resolveCorrelationId(correlationIdHeader, request);
        String triggerType = (request != null && request.triggerType() != null && !request.triggerType().isBlank())
                ? request.triggerType().trim()
                : DEFAULT_TRIGGER_TYPE;

        String actorId = extractActorId(authentication);
        String actorRole = extractPrimaryAuthorizedRole(authentication);

        log.info("Received assessment request: projectId={}, triggerType={}, correlationId={}, actorId={}, actorRole={}",
                projectId, triggerType, correlationId, actorId, actorRole);

        ProjectAssessmentResponse response = projectAssessmentService.assessProject(
                projectId, triggerType, correlationId, actorId, actorRole);

        return ResponseEntity.ok()
                .header("X-Correlation-ID", correlationId.toString())
                .body(response);
    }

    /**
     * Retrieves historical risk assessments for an existing MPLADS project.
     *
     * @param projectId The unique project identifier (UUID)
     * @return List of historical assessments ordered newest first
     */
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAssessProject(authentication, #projectId)")
    @GetMapping("/{projectId}/assessments")
    @Operation(
        summary = "Retrieve historical risk assessments for an MPLADS project",
        description = "Returns all persisted assessments for the specified project ordered newest first with deterministic tie-breaking. " +
                      "Note: assessmentSummary.disclaimer is an application presentation-level audit notice, not a persisted schema column or AI model output."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Assessment history successfully retrieved"),
        @ApiResponse(responseCode = "400", description = "Invalid project UUID format"),
        @ApiResponse(responseCode = "401", description = "Unauthorized - authentication required"),
        @ApiResponse(responseCode = "403", description = "Forbidden - insufficient role or geographical permission"),
        @ApiResponse(responseCode = "404", description = "Project not found with the specified UUID"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<List<HistoricalAssessmentResponse>> getAssessmentHistory(
            @Parameter(description = "UUID of the project", required = true)
            @PathVariable("projectId") UUID projectId) {

        log.info("Received request for assessment history: projectId={}", projectId);
        List<HistoricalAssessmentResponse> history = projectAssessmentService.getAssessmentHistory(projectId);
        return ResponseEntity.ok(history);
    }

    /**
     * Retrieves the single most recent persisted risk assessment for an existing MPLADS project.
     *
     * @param projectId The unique project identifier (UUID)
     * @return Latest historical assessment including summary and engine results
     */
    @PreAuthorize("hasAnyRole('NIRIKSHAN_ADMIN', 'RISK_ANALYST', 'DISTRICT_REVIEWER') and @projectSecurityService.canAssessProject(authentication, #projectId)")
    @GetMapping("/{projectId}/assessments/latest")
    @Operation(
        summary = "Retrieve latest risk assessment for an MPLADS project",
        description = "Returns the single most recent persisted assessment including summary and engine results. " +
                      "Note: assessmentSummary.disclaimer is an application presentation-level audit notice, not a persisted schema column or AI model output."
    )
    @ApiResponses(value = {
        @ApiResponse(responseCode = "200", description = "Latest assessment successfully retrieved",
                     content = @Content(schema = @Schema(implementation = HistoricalAssessmentResponse.class))),
        @ApiResponse(responseCode = "400", description = "Invalid project UUID format"),
        @ApiResponse(responseCode = "401", description = "Unauthorized - authentication required"),
        @ApiResponse(responseCode = "403", description = "Forbidden - insufficient role or geographical permission"),
        @ApiResponse(responseCode = "404", description = "Project not found or no assessment exists for this project"),
        @ApiResponse(responseCode = "500", description = "Internal server error")
    })
    public ResponseEntity<HistoricalAssessmentResponse> getLatestAssessment(
            @Parameter(description = "UUID of the project", required = true)
            @PathVariable("projectId") UUID projectId) {

        log.info("Received request for latest assessment: projectId={}", projectId);
        HistoricalAssessmentResponse latest = projectAssessmentService.getLatestAssessment(projectId);
        return ResponseEntity.ok(latest);
    }

    private String extractActorId(Authentication authentication) {
        if (authentication == null) {
            return null;
        }
        if (authentication instanceof JwtAuthenticationToken jwtToken) {
            return jwtToken.getToken().getSubject();
        }
        if (authentication.getPrincipal() instanceof Jwt jwt) {
            return jwt.getSubject();
        }
        return authentication.getName();
    }

    private String extractPrimaryAuthorizedRole(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities() == null) {
            return "UNKNOWN";
        }
        List<String> authorizedRolesByPriority = List.of("NIRIKSHAN_ADMIN", "RISK_ANALYST", "DISTRICT_REVIEWER");
        Set<String> authorityNames = new java.util.HashSet<>();
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if (authority != null && authority.getAuthority() != null) {
                authorityNames.add(authority.getAuthority());
            }
        }

        for (String role : authorizedRolesByPriority) {
            if (authorityNames.contains("ROLE_" + role) || authorityNames.contains(role)) {
                return role;
            }
        }
        return "AUTHENTICATED_USER";
    }

    private UUID resolveCorrelationId(String headerVal, AssessmentTriggerRequest request) {
        if (headerVal != null && !headerVal.isBlank()) {
            try {
                return UUID.fromString(headerVal.trim());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid X-Correlation-ID header format: must be a valid UUID");
            }
        }
        if (request != null && request.correlationId() != null) {
            return request.correlationId();
        }
        return UUID.randomUUID();
    }
}
