package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MeasurementBookDto(
        UUID id,
        String mbNumber,
        LocalDate dateOfIssue,
        String custodianJeRef,
        String supervisingAeRef,
        String status,
        List<MbEntryDto> entries
) {}
