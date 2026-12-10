package com.nirikshan.client.circuitbreaker;

import java.util.UUID;

public class CircuitBreakerOpenException extends RuntimeException {

    private final UUID correlationId;

    public CircuitBreakerOpenException(String message, UUID correlationId) {
        super(message);
        this.correlationId = correlationId;
    }

    public UUID getCorrelationId() {
        return correlationId;
    }
}
