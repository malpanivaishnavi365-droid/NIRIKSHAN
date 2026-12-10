package com.nirikshan.client.circuitbreaker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AiServiceCircuitBreakerTest {

    private AiServiceCircuitBreaker breaker;

    @BeforeEach
    void setUp() {
        // 3 failures to trip, 50ms cooldown for fast and jitter-free test execution
        breaker = new AiServiceCircuitBreaker(3, 50);
    }

    @Test
    @DisplayName("Initial state should be CLOSED with 0 consecutive failures")
    void testInitialStateClosed() {
        assertEquals(CircuitBreakerState.CLOSED, breaker.getState());
        assertEquals(0, breaker.getConsecutiveFailures());
        assertDoesNotThrow(() -> breaker.acquirePermission(UUID.randomUUID()));
    }

    @Test
    @DisplayName("Failures below threshold should keep circuit CLOSED")
    void testFailuresBelowThreshold() {
        UUID corrId = UUID.randomUUID();
        breaker.recordFailure(new RuntimeException("Error 1"), corrId);
        breaker.recordFailure(new RuntimeException("Error 2"), corrId);

        assertEquals(2, breaker.getConsecutiveFailures());
        assertEquals(CircuitBreakerState.CLOSED, breaker.getState());
        assertDoesNotThrow(() -> breaker.acquirePermission(corrId));
    }

    @Test
    @DisplayName("Reaching failure threshold should trip circuit to OPEN")
    void testThresholdTripsToOpen() {
        UUID corrId = UUID.randomUUID();
        breaker.recordFailure(new RuntimeException("Error 1"), corrId);
        breaker.recordFailure(new RuntimeException("Error 2"), corrId);
        breaker.recordFailure(new RuntimeException("Error 3"), corrId);

        assertEquals(CircuitBreakerState.OPEN, breaker.getState());
        assertThrows(CircuitBreakerOpenException.class, () -> breaker.acquirePermission(corrId));
    }

    @Test
    @DisplayName("Cooldown expiration should transition circuit OPEN to HALF_OPEN probe")
    void testCooldownTransitionToHalfOpen() throws InterruptedException {
        UUID corrId = UUID.randomUUID();
        breaker.recordFailure(new RuntimeException("1"), corrId);
        breaker.recordFailure(new RuntimeException("2"), corrId);
        breaker.recordFailure(new RuntimeException("3"), corrId);

        assertEquals(CircuitBreakerState.OPEN, breaker.getState());

        Thread.sleep(100); // 100ms > 50ms cooldown

        // Next acquirePermission transitions to HALF_OPEN probe mode
        assertDoesNotThrow(() -> breaker.acquirePermission(corrId));
        assertEquals(CircuitBreakerState.HALF_OPEN, breaker.getState());
    }

    @Test
    @DisplayName("Success in HALF_OPEN should reset circuit to CLOSED")
    void testSuccessInHalfOpenResetsToClosed() throws InterruptedException {
        UUID corrId = UUID.randomUUID();
        breaker.recordFailure(new RuntimeException("1"), corrId);
        breaker.recordFailure(new RuntimeException("2"), corrId);
        breaker.recordFailure(new RuntimeException("3"), corrId);

        Thread.sleep(100);
        breaker.acquirePermission(corrId);
        assertEquals(CircuitBreakerState.HALF_OPEN, breaker.getState());

        breaker.recordSuccess();
        assertEquals(CircuitBreakerState.CLOSED, breaker.getState());
        assertEquals(0, breaker.getConsecutiveFailures());
    }

    @Test
    @DisplayName("Manual reset restores CLOSED state")
    void testManualReset() {
        UUID corrId = UUID.randomUUID();
        breaker.recordFailure(new RuntimeException("1"), corrId);
        breaker.recordFailure(new RuntimeException("2"), corrId);
        breaker.recordFailure(new RuntimeException("3"), corrId);

        breaker.reset();
        assertEquals(CircuitBreakerState.CLOSED, breaker.getState());
        assertEquals(0, breaker.getConsecutiveFailures());
    }
}
