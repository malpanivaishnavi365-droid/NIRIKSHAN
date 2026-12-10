# NIRIKSHAN (निरीक्षण) — Observability, Metrics & Healthchecks
## Logging, Distributed Tracing & Circuit Breaking

### 1. Structured Logging & Distributed Tracing
NIRIKSHAN implements unified request tracking via `CorrelationIdFilter.java`:
- Header: `X-Correlation-ID` (UUID or client-provided unique identifier).
- Slf4j MDC: Injected as `correlationId` into every thread log line.
- Response Header: Mirrored back to clients for client-server traceability.
- Sensitive Field Sanitization: Passwords, authorization tokens, personal identifying information, and raw document contents are strictly redacted from logs.

---

### 2. Microservice Circuit Breaker (`AiServiceCircuitBreaker.java`)
Protects against thread exhaustion when the Python AI service is overloaded:
```
       [ Normal Operations ]
                 │
                 ▼
       ┌───────────────────┐
       │   CLOSED State    │ ◄──────────────────────────────┐
       └─────────┬─────────┘                                │
                 │ 3 consecutive failures                   │ Probe call succeeds
                 ▼                                          │
       ┌───────────────────┐        10-second cooldown      ├─────────────────────┐
       │    OPEN State     ├──────────────────────────────► │   HALF_OPEN State   │
       └───────────────────┘                                └──────────┬──────────┘
        (Fast-Fails Calls)                                             │ Probe call fails
                                                                       ▼
                                                             (Trips back to OPEN)
```

---

### 3. Separated Health Probe Endpoints (`HealthController.java`)
- **Liveness (`/health/live`)**: Public endpoint returning HTTP 200 `{"status": "UP"}` confirming the JVM application container is running.
- **Readiness (`/health/ready`)**: Public endpoint indicating whether the application is safe to receive traffic (`{"status": "READY"}` or `{"status": "DEGRADED"}`).
- **Dependency Diagnostics (`/health/dependencies`)**: Authenticated endpoint restricted to `NIRIKSHAN_ADMIN` exposing circuit breaker states, database connection status, and evidence vault availability.
