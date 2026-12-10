package com.nirikshan.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nirikshan.exception.ApiErrorResponse;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

/**
 * Handles access denied scenarios (authenticated caller lacking required roles)
 * by returning a standardized, safe ApiErrorResponse with HTTP 403 Forbidden status.
 */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(RestAccessDeniedHandler.class);
    private final ObjectMapper objectMapper;

    public RestAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException, ServletException {
        log.warn("Access denied for request to '{}': {}", request.getRequestURI(), accessDeniedException.getMessage());

        UUID correlationId = extractCorrelationId(request);
        ApiErrorResponse errorResponse = ApiErrorResponse.of(
                HttpStatus.FORBIDDEN.getReasonPhrase(),
                "Access denied: Caller lacks required authorization to access this resource.",
                HttpStatus.FORBIDDEN.value(),
                request.getRequestURI(),
                correlationId
        );

        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getOutputStream(), errorResponse);
    }

    private UUID extractCorrelationId(HttpServletRequest request) {
        String header = request.getHeader("X-Correlation-ID");
        if (header != null && !header.isBlank()) {
            try {
                return UUID.fromString(header.trim());
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
