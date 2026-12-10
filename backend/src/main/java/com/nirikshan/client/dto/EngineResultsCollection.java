package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record EngineResultsCollection(
    CostAnomalyEngineResult costAnomaly,
    DuplicateDetectionEngineResult duplicateRisk,
    DelayPredictionEngineResult delayRisk,
    ProgressExpenditureEngineResult progressSpendDivergence,
    VisualEvidenceEngineResult visualEvidence
) {}
