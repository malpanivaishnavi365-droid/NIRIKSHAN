package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DuplicateMatchFinding(
    String candidateProjectId,
    String workCode,
    String candidateTitle,
    String candidateCategory,
    Double spatialDistanceMeters,
    String spatialProximityBand,
    Double textualSimilarityScore,
    boolean categoryMatch,
    String matchCategory,
    Double matchRiskScore,
    String explanation,
    String humanVerificationRecommendation
) {}
