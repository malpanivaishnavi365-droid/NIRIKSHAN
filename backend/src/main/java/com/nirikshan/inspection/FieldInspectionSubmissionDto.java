package com.nirikshan.inspection;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.UUID;

/**
 * Data Transfer Object for Field Inspector site inspection submissions.
 * Specifically handles both offline drafts and live synchronizations, separating
 * client capture timestamps from server receipt timestamps.
 */
public record FieldInspectionSubmissionDto(
        @NotNull UUID projectId,
        @NotBlank String stageObserved,
        @NotNull @Min(0) @Max(100) Double physicalProgressPct,
        String summaryRemarks,
        String mbNumber,
        Double gpsLatitude,
        Double gpsLongitude,
        Double gpsAccuracyMeters,
        @NotNull Instant clientCapturedAt,
        String offlineDraftId
) {}
