package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.OffsetDateTime;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AssessmentSummary(
    UUID projectId,
    Double verificationPriorityScore,
    String priorityLevel,
    Double dataCompletenessIndex,
    String completenessStatus,
    OffsetDateTime evaluatedAt,
    String modelVersion,
    String disclaimer
) {}
