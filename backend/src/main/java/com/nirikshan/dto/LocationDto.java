package com.nirikshan.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LocationDto(
        Double latitude,
        Double longitude,
        String precision
) {}
