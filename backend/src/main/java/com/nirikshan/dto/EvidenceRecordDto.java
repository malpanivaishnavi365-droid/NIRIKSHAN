package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EvidenceRecordDto(
        UUID id,
        String evidenceType,
        String recordReference,
        String sha256Hash,
        String sourcePlatform,
        String verifiedByAgency,
        OffsetDateTime capturedAt
) {}
