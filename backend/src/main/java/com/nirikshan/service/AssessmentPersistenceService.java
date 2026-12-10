package com.nirikshan.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nirikshan.client.dto.*;
import com.nirikshan.entity.EngineAssessmentResult;
import com.nirikshan.entity.Project;
import com.nirikshan.entity.ProjectRiskAssessment;
import com.nirikshan.repository.ProjectRiskAssessmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.*;

/**
 * Service responsible for the atomic persistence of AI assessment results
 * and engine evaluation records into the relational database.
 *
 * Guarantees:
 * 1. Atomic write of parent ProjectRiskAssessment and all child EngineAssessmentResults.
 * 2. Immutable history: every assessment creates a new historical record with timestamp.
 * 3. Graceful handling of null/insufficient data scores and missing engine results.
 * 4. Proper serialization of explainability and engine metadata into JSONB columns.
 */
@Service
public class AssessmentPersistenceService {

    private static final Logger log = LoggerFactory.getLogger(AssessmentPersistenceService.class);

    private final ProjectRiskAssessmentRepository assessmentRepository;
    private final ObjectMapper objectMapper;

    public AssessmentPersistenceService(
            ProjectRiskAssessmentRepository assessmentRepository,
            ObjectMapper objectMapper) {
        this.assessmentRepository = assessmentRepository;
        this.objectMapper = objectMapper;
    }

    /**
     * Persists a completed project assessment response atomically.
     *
     * @param project The domain project aggregate
     * @param response The AI service response
     * @return The persisted ProjectRiskAssessment entity with its child engine results
     */
    @Transactional
    public ProjectRiskAssessment persistAssessment(Project project, ProjectAssessmentResponse response) {
        return persistAssessment(project, response, null, null);
    }

    /**
     * Persists a completed project assessment response atomically with authenticated actor attribution.
     *
     * @param project The domain project aggregate
     * @param response The AI service response
     * @param actorId The authenticated actor identity (JWT subject)
     * @param actorRole The authorized role of the caller
     * @return The persisted ProjectRiskAssessment entity with its child engine results
     */
    @Transactional
    public ProjectRiskAssessment persistAssessment(Project project, ProjectAssessmentResponse response, String actorId, String actorRole) {
        if (project == null || project.getId() == null) {
            throw new IllegalArgumentException("Project and its identifier must not be null");
        }
        if (response == null || response.assessmentSummary() == null) {
            throw new IllegalArgumentException("Assessment response and summary must not be null");
        }

        AssessmentSummary summary = response.assessmentSummary();
        log.info("Persisting assessment result for project: id={}, workCode={}, modelVersion={}",
                project.getId(), project.getWorkCode(), summary.modelVersion());

        ProjectRiskAssessment assessment = new ProjectRiskAssessment();
        assessment.setProject(project);
        assessment.setAssessmentTimestamp(summary.evaluatedAt() != null ? summary.evaluatedAt() : OffsetDateTime.now());
        assessment.setModelVersion(summary.modelVersion() != null ? summary.modelVersion() : "v1.0.0");
        assessment.setPriorityLevel(summary.priorityLevel() != null ? summary.priorityLevel() : "UNKNOWN");
        assessment.setCompletenessStatus(summary.completenessStatus() != null ? summary.completenessStatus() : "UNKNOWN");

        if (summary.verificationPriorityScore() != null) {
            assessment.setVerificationPriorityScore(
                    BigDecimal.valueOf(summary.verificationPriorityScore()).setScale(2, RoundingMode.HALF_UP));
        } else {
            assessment.setVerificationPriorityScore(null);
        }

        if (summary.dataCompletenessIndex() != null) {
            assessment.setDataCompletenessIndex(
                    BigDecimal.valueOf(summary.dataCompletenessIndex()).setScale(3, RoundingMode.HALF_UP));
        } else {
            assessment.setDataCompletenessIndex(BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP));
        }

        // Serialize primary risk drivers and cross-evidence triangulation into primary_risk_factors JSONB
        List<PrimaryRiskDriver> riskDrivers = response.explainability() != null && response.explainability().primaryRiskDrivers() != null
                ? response.explainability().primaryRiskDrivers()
                : Collections.emptyList();

        Map<String, Object> primaryFactorsPayload = new LinkedHashMap<>();
        if (actorId != null && !actorId.isBlank()) {
            Map<String, Object> triggeredBy = new LinkedHashMap<>();
            triggeredBy.put("actorId", actorId);
            triggeredBy.put("role", actorRole != null ? actorRole : "UNKNOWN");
            primaryFactorsPayload.put("triggeredBy", triggeredBy);
        }
        primaryFactorsPayload.put("drivers", riskDrivers);

        if (response.crossEvidenceTriangulation() != null) {
            CrossEvidenceTriangulation tri = response.crossEvidenceTriangulation();
            Map<String, Object> triMap = new LinkedHashMap<>();
            // Preserves all four flags without coercing null to false
            triMap.put("costDelayPlausible", tri.costDelayPlausible());
            triMap.put("progressPhotoConsistent", tri.progressPhotoConsistent());
            triMap.put("duplicateBoundarySuspicious", tri.duplicateBoundarySuspicious());
            triMap.put("contractorOvercommitted", tri.contractorOvercommitted());
            // Also retain canonical AI schema names
            triMap.put("isMbExpenditureSynchronized", tri.isMbExpenditureSynchronized());
            triMap.put("isVisualStageConsistent", tri.isVisualStageConsistent());
            triMap.put("isGeotagWithinTolerance", tri.isGeotagWithinTolerance());
            triMap.put("duplicateSpatialFound", tri.duplicateSpatialFound());
            primaryFactorsPayload.put("crossEvidenceTriangulation", triMap);
        } else {
            primaryFactorsPayload.put("crossEvidenceTriangulation", null);
        }

        assessment.setPrimaryRiskFactors(toJson(primaryFactorsPayload));

        List<SuggestedFieldCheckpoint> checkpoints = response.explainability() != null && response.explainability().suggestedFieldCheckpoints() != null
                ? response.explainability().suggestedFieldCheckpoints()
                : Collections.emptyList();
        assessment.setSuggestedFieldCheckpoints(toJson(checkpoints));

        // Map child engine results
        if (response.engineResults() != null) {
            EngineResultsCollection engines = response.engineResults();

            // 1. Cost Anomaly
            if (engines.costAnomaly() != null) {
                assessment.addEngineResult(mapCostAnomalyResult(engines.costAnomaly()));
            }

            // 2. Duplicate Detection
            if (engines.duplicateRisk() != null) {
                assessment.addEngineResult(mapDuplicateResult(engines.duplicateRisk()));
            }

            // 3. Delay Prediction
            if (engines.delayRisk() != null) {
                assessment.addEngineResult(mapDelayResult(engines.delayRisk()));
            }

            // 4. Progress Expenditure
            if (engines.progressSpendDivergence() != null) {
                assessment.addEngineResult(mapProgressSpendResult(engines.progressSpendDivergence()));
            }

            // 5. Visual Evidence
            if (engines.visualEvidence() != null) {
                assessment.addEngineResult(mapVisualEvidenceResult(engines.visualEvidence()));
            }
        }

        ProjectRiskAssessment saved = assessmentRepository.save(assessment);
        log.info("Successfully persisted risk assessment: assessmentId={}, projectId={}, engineResultsCount={}",
                saved.getId(), project.getId(), saved.getEngineResults().size());

        return saved;
    }

    /**
     * Retrieves the assessment history for a project, newest first, with deterministic tie-breaking.
     */
    @Transactional(readOnly = true)
    public List<ProjectRiskAssessment> getAssessmentHistory(UUID projectId) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project identifier must not be null");
        }
        return assessmentRepository.findByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId);
    }

    /**
     * Retrieves the latest assessment for a project, with deterministic tie-breaking.
     */
    @Transactional(readOnly = true)
    public Optional<ProjectRiskAssessment> getLatestAssessment(UUID projectId) {
        if (projectId == null) {
            throw new IllegalArgumentException("Project identifier must not be null");
        }
        return assessmentRepository.findTopByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId);
    }

    private EngineAssessmentResult mapCostAnomalyResult(CostAnomalyEngineResult res) {
        EngineAssessmentResult entity = new EngineAssessmentResult();
        entity.setEngineName(res.engineName() != null ? res.engineName() : "COST_ANOMALY");
        entity.setStatus(res.status() != null ? res.status() : "UNKNOWN");
        entity.setScore(toScore(res.score()));
        entity.setConfidence(toConfidence(res.confidence()));
        entity.setLimitations(res.limitations());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("engineName", res.engineName());
        meta.put("findingCategory", res.findingCategory());
        meta.put("explanation", res.explanation());
        meta.put("confidenceNote", res.confidenceNote());
        meta.put("observedValues", res.observedValues());
        meta.put("comparisonBasis", res.comparisonBasis());
        meta.put("humanVerificationRecommendation", res.humanVerificationRecommendation());
        meta.put("supportingEvidenceRefs", res.supportingEvidenceRefs());
        meta.put("supportingProjectRefs", res.supportingProjectRefs());
        meta.put("supportingRecordRefs", res.supportingRecordRefs());
        meta.put("findings", res.findings());
        entity.setEngineMetadata(toJson(meta));

        return entity;
    }

    private EngineAssessmentResult mapDuplicateResult(DuplicateDetectionEngineResult res) {
        EngineAssessmentResult entity = new EngineAssessmentResult();
        entity.setEngineName(res.engineName() != null ? res.engineName() : "DUPLICATE_DETECTION");
        entity.setStatus(res.status() != null ? res.status() : "UNKNOWN");
        entity.setScore(toScore(res.score()));
        entity.setConfidence(toConfidence(res.confidence()));
        entity.setLimitations(res.limitations());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("engineName", res.engineName());
        meta.put("findingCategory", res.findingCategory());
        meta.put("explanation", res.explanation());
        meta.put("confidenceNote", res.confidenceNote());
        meta.put("screenedCandidatesCount", res.screenedCandidatesCount());
        meta.put("highestRiskScore", res.highestRiskScore());
        meta.put("closestDistanceMeters", res.closestDistanceMeters());
        meta.put("observedValues", res.observedValues());
        meta.put("comparisonBasis", res.comparisonBasis());
        meta.put("humanVerificationRecommendation", res.humanVerificationRecommendation());
        meta.put("supportingEvidenceRefs", res.supportingEvidenceRefs());
        meta.put("supportingProjectRefs", res.supportingProjectRefs());
        meta.put("supportingRecordRefs", res.supportingRecordRefs());
        meta.put("findings", res.findings());
        entity.setEngineMetadata(toJson(meta));

        return entity;
    }

    private EngineAssessmentResult mapDelayResult(DelayPredictionEngineResult res) {
        EngineAssessmentResult entity = new EngineAssessmentResult();
        entity.setEngineName(res.engineName() != null ? res.engineName() : "DELAY_PREDICTION");
        entity.setStatus(res.status() != null ? res.status() : "UNKNOWN");
        entity.setScore(toScore(res.score()));
        entity.setConfidence(toConfidence(res.confidence()));
        entity.setLimitations(res.limitations());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("engineName", res.engineName());
        meta.put("findingCategory", res.findingCategory());
        meta.put("explanation", res.explanation());
        meta.put("confidenceNote", res.confidenceNote());
        meta.put("observedValues", res.observedValues());
        meta.put("comparisonBasis", res.comparisonBasis());
        meta.put("humanVerificationRecommendation", res.humanVerificationRecommendation());
        meta.put("supportingEvidenceRefs", res.supportingEvidenceRefs());
        meta.put("supportingProjectRefs", res.supportingProjectRefs());
        meta.put("supportingRecordRefs", res.supportingRecordRefs());
        meta.put("findings", res.findings());
        entity.setEngineMetadata(toJson(meta));

        return entity;
    }

    private EngineAssessmentResult mapProgressSpendResult(ProgressExpenditureEngineResult res) {
        EngineAssessmentResult entity = new EngineAssessmentResult();
        entity.setEngineName(res.engineName() != null ? res.engineName() : "PROGRESS_EXPENDITURE");
        entity.setStatus(res.status() != null ? res.status() : "UNKNOWN");
        entity.setScore(toScore(res.score()));
        entity.setConfidence(toConfidence(res.confidence()));
        entity.setLimitations(res.limitations());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("engineName", res.engineName());
        meta.put("findingCategory", res.findingCategory());
        meta.put("explanation", res.explanation());
        meta.put("confidenceNote", res.confidenceNote());
        meta.put("divergenceIndex", res.divergenceIndex());
        meta.put("observedValues", res.observedValues());
        meta.put("comparisonBasis", res.comparisonBasis());
        meta.put("humanVerificationRecommendation", res.humanVerificationRecommendation());
        meta.put("supportingEvidenceRefs", res.supportingEvidenceRefs());
        meta.put("supportingProjectRefs", res.supportingProjectRefs());
        meta.put("supportingRecordRefs", res.supportingRecordRefs());
        meta.put("findings", res.findings());
        entity.setEngineMetadata(toJson(meta));

        return entity;
    }

    private EngineAssessmentResult mapVisualEvidenceResult(VisualEvidenceEngineResult res) {
        EngineAssessmentResult entity = new EngineAssessmentResult();
        entity.setEngineName(res.engineName() != null ? res.engineName() : "VISUAL_EVIDENCE");
        entity.setStatus(res.status() != null ? res.status() : "UNKNOWN");
        entity.setScore(toScore(res.score()));
        entity.setConfidence(toConfidence(res.confidence()));
        entity.setLimitations(res.limitations());

        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("engineName", res.engineName());
        meta.put("findingCategory", res.findingCategory());
        meta.put("explanation", res.explanation());
        meta.put("confidenceNote", res.confidenceNote());
        meta.put("trackAMetadataDiscrepancyScore", res.trackAMetadataDiscrepancyScore());
        meta.put("trackBStageDiscrepancyScore", res.trackBStageDiscrepancyScore());
        meta.put("trackAMetadataConsistencyScore", res.trackAMetadataConsistencyScore());
        meta.put("trackBStageClassificationScore", res.trackBStageClassificationScore());
        meta.put("observedValues", res.observedValues());
        meta.put("comparisonBasis", res.comparisonBasis());
        meta.put("humanVerificationRecommendation", res.humanVerificationRecommendation());
        meta.put("supportingEvidenceRefs", res.supportingEvidenceRefs());
        meta.put("supportingProjectRefs", res.supportingProjectRefs());
        meta.put("supportingRecordRefs", res.supportingRecordRefs());
        meta.put("findings", res.findings());
        entity.setEngineMetadata(toJson(meta));

        return entity;
    }

    private BigDecimal toScore(Double val) {
        if (val == null) {
            return null;
        }
        return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal toConfidence(Double val) {
        if (val == null) {
            return null;
        }
        return BigDecimal.valueOf(val).setScale(3, RoundingMode.HALF_UP);
    }

    private String toJson(Object obj) {
        if (obj == null) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize object to JSON: {}", e.getMessage(), e);
            return "[]";
        }
    }
}
