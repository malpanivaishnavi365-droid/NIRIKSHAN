package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProjectEvidenceDto(
        List<PhotoEvidenceDto> photos,
        List<EvidenceRecordDto> evidenceRecords
) {}
