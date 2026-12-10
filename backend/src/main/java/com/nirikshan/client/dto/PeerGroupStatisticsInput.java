package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record PeerGroupStatisticsInput(
    int sampleCount,
    double meanRate,
    double stdDevRate,
    double medianRate,
    double p25Rate,
    double p75Rate,
    String ratePeriod,
    String selectionCriteria,
    String confidenceLimitation
) {}
