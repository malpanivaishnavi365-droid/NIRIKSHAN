package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FieldInspectionDto(
        UUID id,
        LocalDate inspectionDate,
        String inspectingOfficerRef,
        String inspectionStage,
        BigDecimal physicalProgressEstimatedPct,
        String observationsSummary,
        String inspectionReportRef,
        List<String> checkpoints
) {}
