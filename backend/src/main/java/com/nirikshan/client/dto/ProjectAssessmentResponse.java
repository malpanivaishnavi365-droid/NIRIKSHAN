package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectAssessmentResponse(
    AssessmentSummary assessmentSummary,
    EngineResultsCollection engineResults,
    CrossEvidenceTriangulation crossEvidenceTriangulation,
    ExplainabilityReport explainability
) {}
