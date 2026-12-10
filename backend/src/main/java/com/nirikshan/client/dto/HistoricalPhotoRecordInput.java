package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record HistoricalPhotoRecordInput(
    String evidenceRef,
    String projectId,
    String workCode,
    String pHash,
    String claimedStage,
    String recordDate
) {}
