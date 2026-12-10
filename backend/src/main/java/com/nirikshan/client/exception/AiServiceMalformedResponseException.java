package com.nirikshan.client.exception;

import java.util.UUID;

/**
 * Exception thrown when the AI service response cannot be deserialized or has an invalid/incomplete structure.
 */
public class AiServiceMalformedResponseException extends AiServiceClientException {

    public AiServiceMalformedResponseException(String message, UUID correlationId) {
        super(message, correlationId);
    }

    public AiServiceMalformedResponseException(String message, UUID correlationId, Throwable cause) {
        super(message, correlationId, cause);
    }
}
