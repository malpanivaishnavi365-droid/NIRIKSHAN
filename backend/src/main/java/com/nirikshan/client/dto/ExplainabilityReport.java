package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Collections;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ExplainabilityReport(
    List<PrimaryRiskDriver> primaryRiskDrivers,
    List<SuggestedFieldCheckpoint> suggestedFieldCheckpoints
) {
    public ExplainabilityReport {
        if (primaryRiskDrivers == null) primaryRiskDrivers = Collections.emptyList();
        if (suggestedFieldCheckpoints == null) suggestedFieldCheckpoints = Collections.emptyList();
    }
}
