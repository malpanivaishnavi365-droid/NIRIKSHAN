package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * DTO representing a persisted historical or latest project risk assessment.
 * Safely exposes persisted AI evaluation results without exposing internal JPA entities
 * or Hibernate proxies.
 *
 * <p><strong>Disclaimer Provenance:</strong> The {@code assessmentSummary.disclaimer} field
 * ("Historical persisted assessment record.") is an application presentation-level audit notice.
 * It is not an AI model output or a database column in the relational schema.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record HistoricalAssessmentResponse(
    @JsonProperty("id")
    UUID id,

    @JsonProperty("assessmentId")
    UUID assessmentId,

    @JsonProperty("projectId")
    UUID projectId,

    @JsonProperty("assessmentTimestamp")
    OffsetDateTime assessmentTimestamp,

    @JsonProperty("modelVersion")
    String modelVersion,

    @JsonProperty("verificationPriorityScore")
    Double verificationPriorityScore,

    @JsonProperty("priorityLevel")
    String priorityLevel,

    @JsonProperty("dataCompletenessIndex")
    Double dataCompletenessIndex,

    @JsonProperty("completenessStatus")
    String completenessStatus,

    @JsonProperty("assessmentSummary")
    AssessmentSummary assessmentSummary,

    @JsonProperty("engineResults")
    EngineResultsCollection engineResults,

    @JsonProperty("crossEvidenceTriangulation")
    CrossEvidenceTriangulation crossEvidenceTriangulation,

    @JsonProperty("explainability")
    ExplainabilityReport explainability
) {
    public HistoricalAssessmentResponse(
            UUID id,
            UUID projectId,
            OffsetDateTime assessmentTimestamp,
            String modelVersion,
            Double verificationPriorityScore,
            String priorityLevel,
            Double dataCompletenessIndex,
            String completenessStatus,
            AssessmentSummary assessmentSummary,
            EngineResultsCollection engineResults,
            CrossEvidenceTriangulation crossEvidenceTriangulation,
            ExplainabilityReport explainability) {
        this(
                id,
                id,
                projectId,
                assessmentTimestamp,
                modelVersion,
                verificationPriorityScore,
                priorityLevel,
                dataCompletenessIndex,
                completenessStatus,
                assessmentSummary,
                engineResults,
                crossEvidenceTriangulation,
                explainability
        );
    }
}
