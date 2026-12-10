package com.nirikshan.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

/**
 * Filter that establishes an end-to-end correlation ID on every HTTP request.
 * Sets the correlation ID into Slf4j MDC for structured logging and ensures an
 * {@code X-Correlation-ID} header is present on the HTTP response.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class CorrelationIdFilter implements Filter {

    public static final String CORRELATION_ID_HEADER = "X-Correlation-ID";
    public static final String MDC_KEY = "correlationId";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        String correlationId = null;

        if (request instanceof HttpServletRequest httpRequest) {
            String header = httpRequest.getHeader(CORRELATION_ID_HEADER);
            if (header != null && !header.isBlank()) {
                correlationId = header.trim();
            }
        }

        if (correlationId == null) {
            correlationId = UUID.randomUUID().toString();
        }

        MDC.put(MDC_KEY, correlationId);

        try {
            chain.doFilter(request, response);
        } finally {
            if (response instanceof HttpServletResponse httpResponse) {
                // If controller did not explicitly set X-Correlation-ID, mirror the filter's correlation ID
                if (!httpResponse.containsHeader(CORRELATION_ID_HEADER)) {
                    httpResponse.setHeader(CORRELATION_ID_HEADER, correlationId);
                }
            }
            MDC.remove(MDC_KEY);
        }
    }
}
