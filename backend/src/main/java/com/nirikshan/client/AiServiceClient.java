package com.nirikshan.client;

import com.nirikshan.client.circuitbreaker.AiServiceCircuitBreaker;
import com.nirikshan.client.circuitbreaker.CircuitBreakerOpenException;
import com.nirikshan.client.dto.ProjectAssessmentRequest;
import com.nirikshan.client.dto.ProjectAssessmentResponse;
import com.nirikshan.client.exception.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.SocketTimeoutException;
import java.util.UUID;

/**
 * Synchronous HTTP client for invoking the NIRIKSHAN Python FastAPI AI microservice.
 *
 * Adheres strictly to:
 * 1. Non-accusatory verification priority semantics.
 * 2. Header-based correlation tracking (X-Correlation-ID).
 * 3. Configurable connection and read timeouts.
 * 4. Circuit breaker resilience (fails fast during sustained outages without blocking worker threads).
 * 5. Explicit error classification (Connection, Timeout, 4xx/5xx, Malformed Structure).
 * 6. Sanitized logging (zero sensitive evidence payloads).
 */
@Component
public class AiServiceClient {

    private static final Logger log = LoggerFactory.getLogger(AiServiceClient.class);
    private static final String ASSESS_ENDPOINT = "/api/v1/ai/assess-project";
    public static final String CORRELATION_ID_HEADER = "X-Correlation-ID";

    private final RestClient restClient;
    private final String baseUrl;
    private final int timeoutMs;
    private final AiServiceCircuitBreaker circuitBreaker;

    @Autowired
    public AiServiceClient(
            RestClient.Builder restClientBuilder,
            @Value("${nirikshan.ai-service.base-url:http://localhost:8000}") String baseUrl,
            @Value("${nirikshan.ai-service.timeout-ms:5000}") int timeoutMs,
            AiServiceCircuitBreaker circuitBreaker) {
        this(
            restClientBuilder
                .baseUrl(baseUrl)
                .requestFactory(createRequestFactory(timeoutMs))
                .build(),
            baseUrl,
            timeoutMs,
            circuitBreaker
        );
    }

    private static SimpleClientHttpRequestFactory createRequestFactory(int timeoutMs) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(timeoutMs);
        requestFactory.setReadTimeout(timeoutMs);
        return requestFactory;
    }

    /**
     * Testing constructor allowing a pre-configured RestClient (e.g. bound to MockRestServiceServer).
     */
    public AiServiceClient(RestClient restClient, String baseUrl, int timeoutMs) {
        this(restClient, baseUrl, timeoutMs, new AiServiceCircuitBreaker(3, 10000));
    }

    public AiServiceClient(RestClient restClient, String baseUrl, int timeoutMs, AiServiceCircuitBreaker circuitBreaker) {
        this.restClient = restClient;
        this.baseUrl = baseUrl;
        this.timeoutMs = timeoutMs;
        this.circuitBreaker = (circuitBreaker != null) ? circuitBreaker : new AiServiceCircuitBreaker(3, 10000);
    }

    /**
     * Executes synchronous assessment against the AI microservice with an auto-generated correlation ID.
     */
    public ProjectAssessmentResponse assessProject(ProjectAssessmentRequest request) {
        return assessProject(request, UUID.randomUUID());
    }

    /**
     * Executes synchronous assessment against the AI microservice with an explicit correlation ID.
     */
    public ProjectAssessmentResponse assessProject(ProjectAssessmentRequest request, UUID correlationId) {
        if (request == null) {
            throw new IllegalArgumentException("ProjectAssessmentRequest must not be null");
        }
        if (correlationId == null) {
            correlationId = UUID.randomUUID();
        }

        String workCode = (request.assessmentContext() != null) ? request.assessmentContext().workCode() : "UNKNOWN";
        UUID projectId = (request.assessmentContext() != null) ? request.assessmentContext().projectId() : null;

        // Circuit Breaker check
        circuitBreaker.acquirePermission(correlationId);

        log.info("Dispatching assessment to AI service: workCode={}, projectId={}, correlationId={}, endpoint={}{}",
                workCode, projectId, correlationId, baseUrl, ASSESS_ENDPOINT);

        long startTime = System.currentTimeMillis();

        try {
            ProjectAssessmentResponse response = restClient.post()
                    .uri(ASSESS_ENDPOINT)
                    .header(CORRELATION_ID_HEADER, correlationId.toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(ProjectAssessmentResponse.class);

            long duration = System.currentTimeMillis() - startTime;

            validateResponseStructure(response, correlationId);

            circuitBreaker.recordSuccess();

            log.info("AI service assessment succeeded in {}ms: workCode={}, projectId={}, score={}, priorityLevel={}, DCI={}, correlationId={}",
                    duration,
                    workCode,
                    projectId,
                    response.assessmentSummary().verificationPriorityScore(),
                    response.assessmentSummary().priorityLevel(),
                    response.assessmentSummary().dataCompletenessIndex(),
                    correlationId);

            return response;

        } catch (ResourceAccessException e) {
            long duration = System.currentTimeMillis() - startTime;
            circuitBreaker.recordFailure(e, correlationId);
            if (isTimeout(e)) {
                log.error("AI service timed out after {}ms (threshold: {}ms): workCode={}, correlationId={}",
                        duration, timeoutMs, workCode, correlationId);
                throw new AiServiceTimeoutException("AI service request timed out after " + timeoutMs + "ms", correlationId, e);
            }
            log.error("Failed to connect to AI service at {} after {}ms: workCode={}, correlationId={}",
                    baseUrl, duration, workCode, correlationId);
            throw new AiServiceConnectionException("Failed to connect to AI service at " + baseUrl, correlationId, e);

        } catch (HttpClientErrorException e) {
            long duration = System.currentTimeMillis() - startTime;
            // Client errors (4xx) do not trip the circuit breaker as they represent request validation errors
            log.error("AI service returned client error HTTP {} in {}ms: correlationId={}",
                    e.getStatusCode().value(), duration, correlationId);
            throw new AiServiceResponseException(
                    "AI service returned client error HTTP " + e.getStatusCode().value(),
                    e.getStatusCode().value(),
                    e.getResponseBodyAsString(),
                    correlationId,
                    e);

        } catch (HttpServerErrorException e) {
            long duration = System.currentTimeMillis() - startTime;
            circuitBreaker.recordFailure(e, correlationId);
            log.error("AI service returned server error HTTP {} in {}ms: correlationId={}",
                    e.getStatusCode().value(), duration, correlationId);
            throw new AiServiceResponseException(
                    "AI service returned server error HTTP " + e.getStatusCode().value(),
                    e.getStatusCode().value(),
                    e.getResponseBodyAsString(),
                    correlationId,
                    e);

        } catch (RestClientResponseException e) {
            long duration = System.currentTimeMillis() - startTime;
            circuitBreaker.recordFailure(e, correlationId);
            log.error("AI service returned error HTTP {} in {}ms: correlationId={}",
                    e.getStatusCode().value(), duration, correlationId);
            throw new AiServiceResponseException(
                    "AI service returned error HTTP " + e.getStatusCode().value(),
                    e.getStatusCode().value(),
                    e.getResponseBodyAsString(),
                    correlationId,
                    e);

        } catch (RestClientException e) {
            long duration = System.currentTimeMillis() - startTime;
            circuitBreaker.recordFailure(e, correlationId);
            log.error("Failed to parse AI service response after {}ms: correlationId={}, error={}",
                    duration, correlationId, e.getMessage());
            throw new AiServiceMalformedResponseException(
                    "Failed to process or deserialise AI service response",
                    correlationId,
                    e);
        }
    }

    private void validateResponseStructure(ProjectAssessmentResponse response, UUID correlationId) {
        if (response == null) {
            throw new AiServiceMalformedResponseException("AI service returned empty/null response payload", correlationId);
        }
        if (response.assessmentSummary() == null) {
            throw new AiServiceMalformedResponseException("AI service response missing required assessmentSummary", correlationId);
        }
        if (response.engineResults() == null) {
            throw new AiServiceMalformedResponseException("AI service response missing required engineResults collection", correlationId);
        }
        if (response.assessmentSummary().priorityLevel() == null) {
            throw new AiServiceMalformedResponseException("AI service response missing assessmentSummary.priorityLevel", correlationId);
        }
    }

    private boolean isTimeout(ResourceAccessException e) {
        Throwable cause = e.getCause();
        while (cause != null) {
            if (cause instanceof SocketTimeoutException || cause.getClass().getSimpleName().contains("Timeout")) {
                return true;
            }
            cause = cause.getCause();
        }
        return e.getMessage() != null && e.getMessage().toLowerCase().contains("timed out");
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public int getTimeoutMs() {
        return timeoutMs;
    }

    public AiServiceCircuitBreaker getCircuitBreaker() {
        return circuitBreaker;
    }
}
