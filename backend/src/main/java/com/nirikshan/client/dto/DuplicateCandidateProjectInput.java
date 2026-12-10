package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record DuplicateCandidateProjectInput(
    String candidateProjectId,
    String workCode,
    String title,
    String description,
    String workCategory,
    Coordinates coordinates,
    Integer sanctionYear
) {}
