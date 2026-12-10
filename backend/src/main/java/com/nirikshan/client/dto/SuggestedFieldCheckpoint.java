package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SuggestedFieldCheckpoint(
    String checkpoint,
    String targetEvidenceRef
) {}
