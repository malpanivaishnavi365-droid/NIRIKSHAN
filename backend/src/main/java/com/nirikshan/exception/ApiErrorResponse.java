package com.nirikshan.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Standardized, safe error response payload for REST API consumers.
 * Internal exceptions, stack traces, and SQL details are never exposed.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiErrorResponse(
    String error,
    String message,
    int status,
    String timestamp,
    String path,
    String correlationId
) {
    public static ApiErrorResponse of(String error, String message, int status, String path, UUID correlationId) {
        return new ApiErrorResponse(
            error,
            message,
            status,
            OffsetDateTime.now().toString(),
            path,
            correlationId != null ? correlationId.toString() : null
        );
    }
}
