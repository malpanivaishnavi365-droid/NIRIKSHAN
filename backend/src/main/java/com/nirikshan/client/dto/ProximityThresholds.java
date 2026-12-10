package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProximityThresholds(
    int strictPoint,
    int clusterBuffer,
    int neighborhoodBuffer
) {
    public ProximityThresholds() {
        this(50, 100, 250);
    }
}
