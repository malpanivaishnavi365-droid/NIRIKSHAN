package com.nirikshan.client.exception;

import java.util.UUID;

/**
 * Exception thrown when a connection or read timeout occurs while communicating with the AI service.
 */
public class AiServiceTimeoutException extends AiServiceClientException {

    public AiServiceTimeoutException(String message, UUID correlationId, Throwable cause) {
        super(message, correlationId, cause);
    }
}
