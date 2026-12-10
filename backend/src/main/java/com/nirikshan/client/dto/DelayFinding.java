package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DelayFinding(
    String category,
    String explanation,
    Integer daysElapsed,
    Integer totalAllocatedDays,
    Double scheduleProgressRatio,
    Double observedMilestonePct,
    Double slippageDaysEstimate,
    Integer contractorActiveWorkload,
    Double contractorPastDelayAvgDays,
    String verificationRecommendation
) {}
