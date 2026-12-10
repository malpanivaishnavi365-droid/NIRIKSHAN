package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ProgressExpenditureFinding(
    String category,
    String explanation,
    double sanctionedAmount,
    double cumulativeExpenditure,
    Double expenditureRatio,
    Double claimedMilestonePct,
    Double progressRatio,
    Double divergenceIndex,
    Double totalMbValue,
    Double latestBillClaimed,
    Double latestBillPassed,
    String verificationRecommendation
) {}
