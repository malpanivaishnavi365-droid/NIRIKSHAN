package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record CostAnalysisItemInput(
    String evidenceRef,
    String sorItemCode,
    String normalizedDescription,
    String specificationGrade,
    int sorEditionYear,
    double quantity,
    String unitOfMeasure,
    double claimedRate,
    String region,
    PeerGroupStatisticsInput peerGroupStatistics
) {}
