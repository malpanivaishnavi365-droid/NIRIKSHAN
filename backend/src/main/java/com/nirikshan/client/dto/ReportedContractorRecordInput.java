package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ReportedContractorRecordInput(
    String contractorId,
    String contractorName,
    int activeWorkloadCount,
    double pastDelayFrequencyRatio,
    double averageDelayDays
) {}
