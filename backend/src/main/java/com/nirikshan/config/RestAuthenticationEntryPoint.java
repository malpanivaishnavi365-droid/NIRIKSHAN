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
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

/**
 * Handles unauthenticated requests by returning a standardized, safe ApiErrorResponse
 * with HTTP 401 Unauthorized status. Internal tokens, secrets, or stack traces are never exposed.
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final Logger log = LoggerFactory.getLogger(RestAuthenticationEntryPoint.class);
    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException, ServletException {
        log.warn("Unauthenticated request to '{}': {}", request.getRequestURI(), authException.getMessage());

        UUID correlationId = extractCorrelationId(request);
        ApiErrorResponse errorResponse = ApiErrorResponse.of(
                HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                "Authentication required: Bearer token is missing, invalid, or expired.",
                HttpStatus.UNAUTHORIZED.value(),
                request.getRequestURI(),
                correlationId
        );

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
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
