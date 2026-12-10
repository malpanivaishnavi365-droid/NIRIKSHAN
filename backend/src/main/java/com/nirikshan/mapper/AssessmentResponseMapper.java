package com.nirikshan.mapper;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nirikshan.client.dto.*;
import com.nirikshan.entity.EngineAssessmentResult;
import com.nirikshan.entity.ProjectRiskAssessment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Maps persisted ProjectRiskAssessment entities and child EngineAssessmentResult entities
 * into safe, immutable HistoricalAssessmentResponse DTOs.
 *
 * Guarantees:
 * - Preserves null scores and counts as null (no zero coercion of scores or screenedCandidatesCount).
 * - Distinguishes between engine statuses (EVALUATED, INSUFFICIENT_DATA, FAILED, UNAVAILABLE).
 * - Faithfully restores explainability risk drivers and cross-evidence triangulation from JSONB.
 * - Prevents exposure of internal JPA entities or lazy-loaded Hibernate proxies.
 * - Explains provenance: AssessmentSummary.disclaimer ("Historical persisted assessment record.")
 *   is an application presentation-level audit notice, not a persisted AI explanation or database column.
 */
@Component
public class AssessmentResponseMapper {

    private static final Logger log = LoggerFactory.getLogger(AssessmentResponseMapper.class);

    private final ObjectMapper objectMapper;

    public AssessmentResponseMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper().findAndRegisterModules();
    }

    public HistoricalAssessmentResponse toResponse(ProjectRiskAssessment pra) {
        return toResponse(pra, null);
    }

    public HistoricalAssessmentResponse toResponse(ProjectRiskAssessment pra, UUID fallbackProjectId) {
        if (pra == null) {
            return null;
        }

        UUID id = pra.getId();
        UUID projectId = fallbackProjectId;
        if (pra.getProject() != null) {
            try {
                projectId = pra.getProject().getId();
            } catch (Exception e) {
                // In case of uninitialized proxy outside transaction
                projectId = fallbackProjectId;
            }
        }

        Double vps = pra.getVerificationPriorityScore() != null ? pra.getVerificationPriorityScore().doubleValue() : null;
        Double dci = pra.getDataCompletenessIndex() != null ? pra.getDataCompletenessIndex().doubleValue() : null;

        AssessmentSummary summary = new AssessmentSummary(
                projectId,
                vps,
                pra.getPriorityLevel(),
                dci,
                pra.getCompletenessStatus(),
                pra.getAssessmentTimestamp(),
                pra.getModelVersion(),
                "Historical persisted assessment record."
        );

        List<PrimaryRiskDriver> drivers = Collections.emptyList();
        CrossEvidenceTriangulation triangulation = null;

        if (pra.getPrimaryRiskFactors() != null && !pra.getPrimaryRiskFactors().isBlank()) {
            try {
                JsonNode root = objectMapper.readTree(pra.getPrimaryRiskFactors());
                if (root.isObject()) {
                    if (root.has("drivers")) {
                        drivers = objectMapper.convertValue(root.get("drivers"), new TypeReference<List<PrimaryRiskDriver>>() {});
                    }
                    if (root.has("crossEvidenceTriangulation") && !root.get("crossEvidenceTriangulation").isNull()) {
                        triangulation = objectMapper.treeToValue(root.get("crossEvidenceTriangulation"), CrossEvidenceTriangulation.class);
                    }
                } else if (root.isArray()) {
                    drivers = objectMapper.convertValue(root, new TypeReference<List<PrimaryRiskDriver>>() {});
                }
            } catch (Exception ex) {
                log.warn("Failed to parse primaryRiskFactors for assessment id={}: {}", id, ex.getMessage());
            }
        }

        List<SuggestedFieldCheckpoint> checkpoints = Collections.emptyList();
        if (pra.getSuggestedFieldCheckpoints() != null && !pra.getSuggestedFieldCheckpoints().isBlank()) {
            try {
                checkpoints = objectMapper.readValue(pra.getSuggestedFieldCheckpoints(), new TypeReference<List<SuggestedFieldCheckpoint>>() {});
            } catch (Exception ex) {
                log.warn("Failed to parse suggestedFieldCheckpoints for assessment id={}: {}", id, ex.getMessage());
            }
        }

        ExplainabilityReport explainability = new ExplainabilityReport(drivers, checkpoints);

        CostAnomalyEngineResult costAnomaly = null;
        DuplicateDetectionEngineResult duplicateRisk = null;
        DelayPredictionEngineResult delayRisk = null;
        ProgressExpenditureEngineResult progressSpend = null;
        VisualEvidenceEngineResult visualEvidence = null;

        if (pra.getEngineResults() != null) {
            for (EngineAssessmentResult ear : pra.getEngineResults()) {
                if (ear == null) continue;
                String rawName = ear.getEngineName();

                ObjectNode node;
                if (ear.getEngineMetadata() != null && !ear.getEngineMetadata().isBlank()) {
                    try {
                        JsonNode parsed = objectMapper.readTree(ear.getEngineMetadata());
                        if (parsed.isObject()) {
                            node = (ObjectNode) parsed;
                        } else {
                            node = objectMapper.createObjectNode();
                        }
                    } catch (Exception ex) {
                        node = objectMapper.createObjectNode();
                    }
                } else {
                    node = objectMapper.createObjectNode();
                }

                node.put("status", ear.getStatus() != null ? ear.getStatus() : "UNKNOWN");
                if (ear.getScore() != null) {
                    node.put("score", ear.getScore().doubleValue());
                } else {
                    node.putNull("score");
                }
                if (ear.getConfidence() != null) {
                    node.put("confidence", ear.getConfidence().doubleValue());
                } else {
                    node.putNull("confidence");
                }
                if (ear.getLimitations() != null) {
                    node.put("limitations", ear.getLimitations());
                } else {
                    node.putNull("limitations");
                }
                if (!node.has("engineName") && rawName != null) {
                    node.put("engineName", rawName);
                }

                String resolvedType = resolveEngineType(rawName, node);
                try {
                    switch (resolvedType) {
                        case "COST_ANOMALY" -> costAnomaly = objectMapper.treeToValue(node, CostAnomalyEngineResult.class);
                        case "DUPLICATE_DETECTION" -> duplicateRisk = objectMapper.treeToValue(node, DuplicateDetectionEngineResult.class);
                        case "DELAY_PREDICTION" -> delayRisk = objectMapper.treeToValue(node, DelayPredictionEngineResult.class);
                        case "PROGRESS_EXPENDITURE" -> progressSpend = objectMapper.treeToValue(node, ProgressExpenditureEngineResult.class);
                        case "VISUAL_EVIDENCE" -> visualEvidence = objectMapper.treeToValue(node, VisualEvidenceEngineResult.class);
                        default -> log.debug("Unrecognized engine result type: rawName={}, resolved={}", rawName, resolvedType);
                    }
                } catch (Exception ex) {
                    log.warn("Failed to map engine result for engine={}: {}", resolvedType, ex.getMessage());
                }
            }
        }

        EngineResultsCollection engineResults = new EngineResultsCollection(
                costAnomaly, duplicateRisk, delayRisk, progressSpend, visualEvidence
        );

        return new HistoricalAssessmentResponse(
                id,
                projectId,
                pra.getAssessmentTimestamp(),
                pra.getModelVersion(),
                vps,
                pra.getPriorityLevel(),
                dci,
                pra.getCompletenessStatus(),
                summary,
                engineResults,
                triangulation,
                explainability
        );
    }

    private String resolveEngineType(String engineName, ObjectNode node) {
        if (engineName != null) {
            String upper = engineName.toUpperCase();
            if (upper.contains("COST") || upper.contains("ITEM RATE")) return "COST_ANOMALY";
            if (upper.contains("DUPLICATE") || upper.contains("SPATIAL-TEMPORAL") || upper.contains("CROSS-SCHEME")) return "DUPLICATE_DETECTION";
            if (upper.contains("DELAY") || upper.contains("FORECASTING")) return "DELAY_PREDICTION";
            if (upper.contains("PROGRESS") || upper.contains("EXPENDITURE") || upper.contains("SPEND")) return "PROGRESS_EXPENDITURE";
            if (upper.contains("VISUAL") || upper.contains("PHOTO")) return "VISUAL_EVIDENCE";
        }

        if (node != null) {
            if (node.has("screenedCandidatesCount") || node.has("highestRiskScore")) return "DUPLICATE_DETECTION";
            if (node.has("divergenceIndex")) return "PROGRESS_EXPENDITURE";
            if (node.has("trackAMetadataDiscrepancyScore") || node.has("trackBStageDiscrepancyScore")) return "VISUAL_EVIDENCE";
        }

        return engineName != null ? engineName.toUpperCase() : "UNKNOWN";
    }
}
