package com.nirikshan.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record ExifMetadataInput(
    Double latitude,
    Double longitude,
    String timestamp,
    String deviceModel,
    Integer orientation
) {}
