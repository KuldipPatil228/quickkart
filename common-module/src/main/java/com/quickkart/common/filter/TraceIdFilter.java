package com.quickkart.common.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Assigns a correlation traceId to each request and logs HTTP request lifecycle timing.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String TRACE_ID_HEADER = "X-Trace-Id";
    public static final String MDC_TRACE_ID_KEY = "traceId";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String incomingTraceId = request.getHeader(TRACE_ID_HEADER);
        String traceId = StringUtils.hasText(incomingTraceId)
                ? incomingTraceId.trim()
                : UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        MDC.put(MDC_TRACE_ID_KEY, traceId);
        response.setHeader(TRACE_ID_HEADER, traceId);

        long startNanos = System.nanoTime();
        String method = request.getMethod();
        String uri = request.getRequestURI();
        boolean noisyAsset = isStaticOrDocsPath(uri);

        if (noisyAsset) {
            log.debug("--> {} {}", method, uri);
        } else {
            log.info("--> {} {}", method, uri);
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
            int status = response.getStatus();
            if (noisyAsset) {
                log.debug("<-- {} {} status={} durationMs={}", method, uri, status, durationMs);
            } else {
                log.info("<-- {} {} status={} durationMs={}", method, uri, status, durationMs);
            }
            MDC.remove(MDC_TRACE_ID_KEY);
        }
    }

    private boolean isStaticOrDocsPath(String uri) {
        return uri.startsWith("/swagger-ui")
                || uri.startsWith("/v3/api-docs")
                || uri.startsWith("/webjars");
    }
}
