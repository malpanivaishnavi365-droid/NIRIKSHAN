package com.nirikshan.exception;

import com.nirikshan.client.circuitbreaker.CircuitBreakerOpenException;
import com.nirikshan.client.exception.*;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.UUID;

/**
 * Centralized exception handler for REST controllers.
 * Ensures consistent, safe API error responses across all failure scenarios
 * while preventing leakage of internal stack traces, SQL, or credentials.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ProjectNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleProjectNotFound(
            ProjectNotFoundException ex, HttpServletRequest request) {
        log.warn("Project not found: {}", ex.getMessage());
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request, null);
    }

    @ExceptionHandler(AssessmentNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleAssessmentNotFound(
            AssessmentNotFoundException ex, HttpServletRequest request) {
        log.warn("Assessment not found: {}", ex.getMessage());
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request, null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoResourceFound(
            NoResourceFoundException ex, HttpServletRequest request) {
        log.warn("Resource not found: {}", ex.getMessage());
        return buildResponse(HttpStatus.NOT_FOUND, ex.getMessage(), request, null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        log.warn("Type mismatch for parameter '{}': value='{}'", ex.getName(), ex.getValue());
        String msg = "Invalid format for parameter '" + ex.getName() + "'";
        if ("projectId".equalsIgnoreCase(ex.getName())) {
            msg = "Invalid project UUID format: " + ex.getValue();
        }
        return buildResponse(HttpStatus.BAD_REQUEST, msg, request, null);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentNotValidException.class,
            IllegalArgumentException.class
    })
    public ResponseEntity<ApiErrorResponse> handleBadRequest(
            Exception ex, HttpServletRequest request) {
        log.warn("Bad request: {}", ex.getMessage());
        String msg = ex.getMessage();
        if (ex instanceof HttpMessageNotReadableException) {
            msg = "Malformed or invalid request body";
        }
        return buildResponse(HttpStatus.BAD_REQUEST, msg, request, null);
    }

    @ExceptionHandler(CircuitBreakerOpenException.class)
    public ResponseEntity<ApiErrorResponse> handleCircuitBreakerOpen(
            CircuitBreakerOpenException ex, HttpServletRequest request) {
        log.warn("AI service circuit breaker open: {}", ex.getMessage());
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "AI assessment microservice is temporarily paused due to repeated failures. Please retry later.",
                request,
                null
        );
    }

    @ExceptionHandler(AiServiceConnectionException.class)
    public ResponseEntity<ApiErrorResponse> handleAiConnection(
            AiServiceConnectionException ex, HttpServletRequest request) {
        log.error("AI service connection failure: correlationId={}, error={}", ex.getCorrelationId(), ex.getMessage());
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "AI assessment microservice is currently unreachable. Please retry later.",
                request,
                ex.getCorrelationId()
        );
    }

    @ExceptionHandler(AiServiceTimeoutException.class)
    public ResponseEntity<ApiErrorResponse> handleAiTimeout(
            AiServiceTimeoutException ex, HttpServletRequest request) {
        log.error("AI service timeout: correlationId={}, error={}", ex.getCorrelationId(), ex.getMessage());
        return buildResponse(
                HttpStatus.SERVICE_UNAVAILABLE,
                "AI assessment microservice timed out while evaluating project evidence. Please retry later.",
                request,
                ex.getCorrelationId()
        );
    }

    @ExceptionHandler({AiServiceResponseException.class, AiServiceMalformedResponseException.class})
    public ResponseEntity<ApiErrorResponse> handleAiBadResponse(
            AiServiceClientException ex, HttpServletRequest request) {
        log.error("AI service bad response: correlationId={}, error={}", ex.getCorrelationId(), ex.getMessage());
        return buildResponse(
                HttpStatus.BAD_GATEWAY,
                "AI assessment microservice returned an invalid or failed response.",
                request,
                ex.getCorrelationId()
        );
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(
            AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Access denied for request to '{}': {}", request.getRequestURI(), ex.getMessage());
        return buildResponse(
                HttpStatus.FORBIDDEN,
                "Access denied: Caller lacks required authorization to access this resource.",
                request,
                null
        );
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthenticationException(
            AuthenticationException ex, HttpServletRequest request) {
        log.warn("Authentication failed for request to '{}': {}", request.getRequestURI(), ex.getMessage());
        return buildResponse(
                HttpStatus.UNAUTHORIZED,
                "Authentication required: Bearer token is missing, invalid, or expired.",
                request,
                null
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGenericException(
            Exception ex, HttpServletRequest request) {
        log.error("Unhandled internal server error: {}", ex.getMessage(), ex);
        return buildResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected internal server error occurred.",
                request,
                null
        );
    }

    private ResponseEntity<ApiErrorResponse> buildResponse(
            HttpStatus status, String message, HttpServletRequest request, UUID correlationId) {
        String path = request != null ? request.getRequestURI() : null;
        UUID resolvedCorrId = correlationId;
        if (resolvedCorrId == null && request != null) {
            String header = request.getHeader("X-Correlation-ID");
            if (header != null && !header.isBlank()) {
                try {
                    resolvedCorrId = UUID.fromString(header.trim());
                } catch (Exception ignored) {
                }
            }
        }
        ApiErrorResponse body = ApiErrorResponse.of(status.getReasonPhrase(), message, status.value(), path, resolvedCorrId);
        return ResponseEntity.status(status).body(body);
    }
}
