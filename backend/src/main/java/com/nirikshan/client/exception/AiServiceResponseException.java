package com.nirikshan.client.exception;

import java.util.UUID;

/**
 * Exception thrown when the AI service returns an HTTP 4xx or 5xx error response.
 */
public class AiServiceResponseException extends AiServiceClientException {

    private final int statusCode;
    private final String responseBody;

    public AiServiceResponseException(String message, int statusCode, String responseBody, UUID correlationId, Throwable cause) {
        super(message, correlationId, cause);
        this.statusCode = statusCode;
        this.responseBody = responseBody;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getResponseBody() {
        return responseBody;
    }
}
