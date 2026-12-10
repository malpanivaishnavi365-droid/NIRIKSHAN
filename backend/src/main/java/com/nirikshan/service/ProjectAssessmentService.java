package com.nirikshan.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nirikshan.client.AiServiceClient;
import com.nirikshan.client.dto.HistoricalAssessmentResponse;
import com.nirikshan.client.dto.ProjectAssessmentRequest;
import com.nirikshan.client.dto.ProjectAssessmentResponse;
import com.nirikshan.client.exception.AiServiceClientException;
import com.nirikshan.entity.Project;
import com.nirikshan.entity.ProjectRiskAssessment;
import com.nirikshan.exception.AssessmentNotFoundException;
import com.nirikshan.mapper.AssessmentResponseMapper;
import com.nirikshan.mapper.ProjectAssessmentRequestMapper;
import com.nirikshan.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Application service that coordinates project risk assessment:
 * 1. Read-only domain aggregation and DTO mapping (inside isolated read transaction via ProjectAssessmentPreparationService).
 * 2. External AI microservice invocation (outside database transaction boundary).
 * 3. Assessment result and engine evaluations persistence (inside isolated write transaction via AssessmentPersistenceService).
 *
 * Guarantees:
 * - Zero database transaction open during external HTTP calls to Python AI service.
 * - Full protection against LazyInitializationException with open-in-view: false.
 * - Atomic persistence of assessment upon successful AI response.
 * - Zero partial/dirty records on AI service failure.
 */
@Service
public class ProjectAssessmentService {

    private static final Logger log = LoggerFactory.getLogger(ProjectAssessmentService.class);

    private final ProjectAssessmentPreparationService preparationService;
    private final AiServiceClient aiServiceClient;
    private final AssessmentPersistenceService persistenceService;
    private final AssessmentResponseMapper responseMapper;

    public ProjectAssessmentService(
            ProjectAssessmentPreparationService preparationService,
            AiServiceClient aiServiceClient,
            AssessmentPersistenceService persistenceService) {
        this(preparationService, aiServiceClient, persistenceService, new AssessmentResponseMapper(new ObjectMapper()));
    }

    @Autowired
    public ProjectAssessmentService(
            ProjectAssessmentPreparationService preparationService,
            AiServiceClient aiServiceClient,
            AssessmentPersistenceService persistenceService,
            AssessmentResponseMapper responseMapper) {
        this.preparationService = preparationService;
        this.aiServiceClient = aiServiceClient;
        this.persistenceService = persistenceService;
        this.responseMapper = responseMapper != null ? responseMapper : new AssessmentResponseMapper(new ObjectMapper());
    }

    /**
     * Executes assessment for a given project identifier with default trigger type and generated correlation ID.
     */
    public ProjectAssessmentResponse assessProject(UUID projectId) {
        return assessProject(projectId, "MANUAL_ASSESSMENT", UUID.randomUUID());
    }

    /**
     * Executes assessment for a given project identifier with explicit trigger type and correlation ID.
     */
    public ProjectAssessmentResponse assessProject(UUID projectId, String triggerType, UUID correlationId) {
        return assessProject(projectId, triggerType, correlationId, null, null);
    }

    /**
     * Executes assessment for a given project identifier with explicit trigger type, correlation ID,
     * and authenticated caller identity attribution.
     */
    public ProjectAssessmentResponse assessProject(UUID projectId, String triggerType, UUID correlationId, String actorId, String actorRole) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project identifier must not be null");
        }
        if (correlationId == null) {
            correlationId = UUID.randomUUID();
        }

        log.info("Starting project assessment orchestration: projectId={}, triggerType={}, correlationId={}, actorId={}, actorRole={}",
                projectId, triggerType, correlationId, actorId, actorRole);

        // 1. Prepare request under isolated read-only transaction (closes before HTTP call)
        PreparedAssessmentContext preparedContext = preparationService.prepareAssessment(projectId, triggerType);
        Project project = preparedContext.project();
        ProjectAssessmentRequest request = preparedContext.request();

        // 2. Synchronously invoke AI service (outside DB transaction boundary)
        try {
            ProjectAssessmentResponse response = aiServiceClient.assessProject(request, correlationId);

            log.info("Project assessment completed successfully: projectId={}, workCode={}, score={}, priorityLevel={}, DCI={}, correlationId={}",
                    projectId,
                    project.getWorkCode(),
                    response.assessmentSummary().verificationPriorityScore(),
                    response.assessmentSummary().priorityLevel(),
                    response.assessmentSummary().dataCompletenessIndex(),
                    correlationId);

            // 3. Persist assessment and engine results under isolated write transaction
            if (persistenceService != null) {
                if (actorId != null || actorRole != null) {
                    persistenceService.persistAssessment(project, response, actorId, actorRole);
                } else {
                    persistenceService.persistAssessment(project, response);
                }
            }

            return response;

        } catch (AiServiceClientException e) {
            log.error("AI assessment failed during service call: projectId={}, workCode={}, correlationId={}, error={}",
                    projectId, project.getWorkCode(), correlationId, e.getMessage());
            throw e;
        }
    }

    /**
     * Retrieves the historical assessments for a project, newest first, mapped to safe response DTOs.
     */
    @Transactional(readOnly = true)
    public List<HistoricalAssessmentResponse> getAssessmentHistory(UUID projectId) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project identifier must not be null");
        }
        log.info("Fetching assessment history for project: id={}", projectId);
        List<ProjectRiskAssessment> entities = persistenceService.getAssessmentHistory(projectId);
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        return entities.stream()
                .map(pra -> responseMapper.toResponse(pra, projectId))
                .toList();
    }

    /**
     * Retrieves the latest persisted assessment for a project, mapped to a safe response DTO.
     * Throws AssessmentNotFoundException if no assessment exists for this project.
     */
    @Transactional(readOnly = true)
    public HistoricalAssessmentResponse getLatestAssessment(UUID projectId) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project identifier must not be null");
        }
        log.info("Fetching latest assessment for project: id={}", projectId);
        return persistenceService.getLatestAssessment(projectId)
                .map(pra -> responseMapper.toResponse(pra, projectId))
                .orElseThrow(() -> new AssessmentNotFoundException(projectId));
    }
}
