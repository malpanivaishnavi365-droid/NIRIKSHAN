package com.nirikshan.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Enforces OWASP-recommended security response headers and API cache-control
 * across all NIRIKSHAN REST API endpoints to safeguard against clickjacking,
 * MIME-type sniffing, cross-site leaks, and sensitive data caching.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 50)
public class SecurityHeadersFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        if (response instanceof HttpServletResponse httpResponse) {
            // Prevent MIME-sniffing
            httpResponse.setHeader("X-Content-Type-Options", "nosniff");

            // Prevent frame embedding (anti-clickjacking)
            httpResponse.setHeader("X-Frame-Options", "DENY");

            // Cross-Site Scripting filter legacy protection
            httpResponse.setHeader("X-XSS-Protection", "1; mode=block");

            // Referrer policy: send origin only on cross-origin requests
            httpResponse.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");

            // Restrict powerful browser features
            httpResponse.setHeader("Permissions-Policy", "camera=(self), microphone=(), geolocation=(self)");

            // Content Security Policy for API endpoints
            httpResponse.setHeader("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'; sandbox");

            // Strict-Transport-Security (HSTS) with 1 year max-age
            httpResponse.setHeader("Strict-Transport-Security", "max-age=31536000; includeSubDomains");

            // Sensitive government decision-support data must not be cached on intermediaries
            if (request instanceof HttpServletRequest httpRequest) {
                String path = httpRequest.getRequestURI();
                if (path != null && !path.contains("/actuator/health") && !path.contains("/swagger-ui") && !path.contains("/v3/api-docs")) {
                    httpResponse.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, private");
                    httpResponse.setHeader("Pragma", "no-cache");
                    httpResponse.setHeader("Expires", "0");
                }
            }
        }

        chain.doFilter(request, response);
    }
}
