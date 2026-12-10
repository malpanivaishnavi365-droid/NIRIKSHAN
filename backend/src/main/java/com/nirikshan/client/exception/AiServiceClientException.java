package com.nirikshan.client.exception;

import java.util.UUID;

/**
 * Base exception for all AI service client errors.
 */
public class AiServiceClientException extends RuntimeException {

    private final UUID correlationId;

    public AiServiceClientException(String message, UUID correlationId) {
        super(message);
        this.correlationId = correlationId;
    }

    public AiServiceClientException(String message, UUID correlationId, Throwable cause) {
        super(message, cause);
        this.correlationId = correlationId;
    }

    public UUID getCorrelationId() {
        return correlationId;
    }
}
