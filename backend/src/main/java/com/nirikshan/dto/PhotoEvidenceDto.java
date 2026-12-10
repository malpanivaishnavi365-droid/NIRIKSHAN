package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PhotoEvidenceDto(
        UUID id,
        UUID evidenceRecordId,
        String photoUrl,
        String caption,
        String photoStage,
        OffsetDateTime capturedAt,
        Double latitude,
        Double longitude,
        String perceptualHash,
        String stageClassification,
        Boolean metadataDiscrepancyFlag
) {}
