package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VisualFinding(
    String evidenceRef,
    String category,
    String explanation,
    String claimedStage,
    Double claimedMilestonePct,
    Double spatialDistanceMeters,
    Integer pHashHammingDistance,
    String collisionEvidenceRef,
    String collisionProjectId,
    String captureTimestamp,
    String humanVerificationRecommendation
) {}
