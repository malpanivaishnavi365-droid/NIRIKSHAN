package com.nirikshan.client.exception;

import java.util.UUID;

/**
 * Exception thrown when the AI service cannot be reached (e.g. connection refused, network host unreachable).
 */
public class AiServiceConnectionException extends AiServiceClientException {

    public AiServiceConnectionException(String message, UUID correlationId, Throwable cause) {
        super(message, correlationId, cause);
    }
}
