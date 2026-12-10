package com.nirikshan.client.circuitbreaker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe finite state machine Circuit Breaker protecting the NIRIKSHAN
 * backend from cascading thread exhaustion when the Python AI microservice
 * is degraded or unreachable.
 *
 * States:
 * - CLOSED: Normal operation; failures increment failure counter.
 * - OPEN: Fast-fail; requests immediately throw CircuitBreakerOpenException without blocking.
 * - HALF_OPEN: Probe state after cooldown duration expires; a single probe call is permitted.
 */
@Component
public class AiServiceCircuitBreaker {

    private static final Logger log = LoggerFactory.getLogger(AiServiceCircuitBreaker.class);

    private final int failureThreshold;
    private final long cooldownMs;

    private final AtomicReference<CircuitBreakerState> state = new AtomicReference<>(CircuitBreakerState.CLOSED);
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicLong lastStateChangeTime = new AtomicLong(System.currentTimeMillis());

    public AiServiceCircuitBreaker(
            @Value("${nirikshan.circuit-breaker.failure-threshold:3}") int failureThreshold,
            @Value("${nirikshan.circuit-breaker.cooldown-ms:10000}") long cooldownMs) {
        this.failureThreshold = Math.max(1, failureThreshold);
        this.cooldownMs = Math.max(1, cooldownMs);
    }

    /**
     * Checks whether execution is permitted. Throws CircuitBreakerOpenException if OPEN.
     */
    public void acquirePermission(UUID correlationId) {
        CircuitBreakerState currentState = state.get();

        if (currentState == CircuitBreakerState.OPEN) {
            long elapsed = System.currentTimeMillis() - lastStateChangeTime.get();
            if (elapsed >= cooldownMs) {
                // Cooldown expired: transition to HALF_OPEN to probe recovery
                if (state.compareAndSet(CircuitBreakerState.OPEN, CircuitBreakerState.HALF_OPEN)) {
                    lastStateChangeTime.set(System.currentTimeMillis());
                    log.info("Circuit breaker cooldown of {}ms expired; transitioning OPEN -> HALF_OPEN (probe mode, correlationId={})",
                            cooldownMs, correlationId);
                    return;
                }
            }
            throw new CircuitBreakerOpenException(
                    "AI service circuit breaker is OPEN (consecutive failures exceeded " + failureThreshold + "). Fast-failing without remote invocation.",
                    correlationId
            );
        }
    }

    /**
     * Registers a successful AI service invocation.
     */
    public void recordSuccess() {
        consecutiveFailures.set(0);
        CircuitBreakerState oldState = state.getAndSet(CircuitBreakerState.CLOSED);
        if (oldState != CircuitBreakerState.CLOSED) {
            lastStateChangeTime.set(System.currentTimeMillis());
            log.info("Circuit breaker received successful response; transitioned {} -> CLOSED", oldState);
        }
    }

    /**
     * Registers a failed AI service invocation.
     */
    public void recordFailure(Throwable cause, UUID correlationId) {
        int failures = consecutiveFailures.incrementAndGet();
        CircuitBreakerState currentState = state.get();

        if (currentState == CircuitBreakerState.HALF_OPEN) {
            // Probe failed; trip immediately back to OPEN
            state.set(CircuitBreakerState.OPEN);
            lastStateChangeTime.set(System.currentTimeMillis());
            log.warn("Circuit breaker probe failed during HALF_OPEN; tripping back to OPEN (correlationId={})", correlationId);
        } else if (currentState == CircuitBreakerState.CLOSED && failures >= failureThreshold) {
            // Threshold exceeded; trip to OPEN
            if (state.compareAndSet(CircuitBreakerState.CLOSED, CircuitBreakerState.OPEN)) {
                lastStateChangeTime.set(System.currentTimeMillis());
                log.warn("Circuit breaker tripped CLOSED -> OPEN after {} consecutive failures (threshold: {}, correlationId={})",
                        failures, failureThreshold, correlationId);
            }
        }
    }

    public CircuitBreakerState getState() {
        return state.get();
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures.get();
    }

    public void reset() {
        state.set(CircuitBreakerState.CLOSED);
        consecutiveFailures.set(0);
        lastStateChangeTime.set(System.currentTimeMillis());
    }
}
