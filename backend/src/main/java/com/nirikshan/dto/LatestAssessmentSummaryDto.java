package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LatestAssessmentSummaryDto(
        Double verificationPriorityScore,
        String priorityLevel,
        Double dataCompletenessIndex,
        String completenessStatus,
        OffsetDateTime evaluatedAt,
        String modelVersion
) {}
