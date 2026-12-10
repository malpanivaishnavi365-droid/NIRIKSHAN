package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CostFinding(
    String evidenceRef,
    String itemCode,
    String category,
    String explanation,
    double observedRate,
    Double cohortMeanRate,
    Double cohortStdDev,
    Double zScore,
    Double deviationPct,
    double quantity,
    String unitOfMeasure,
    double computedAmount,
    String comparisonBasis,
    String verificationRecommendation
) {}
