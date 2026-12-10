package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProjectMasterInput(
    String title,
    String description,
    String workCategory,
    String district,
    String state,
    Coordinates coordinates,
    ProximityThresholds proximityThresholdsMeters
) {}
