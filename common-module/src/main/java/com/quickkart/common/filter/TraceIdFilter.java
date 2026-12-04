package com.quickkart.common.filter;

import com.quickkart.common.config.CommonTraceProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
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
@RequiredArgsConstructor
@EnableConfigurationProperties(CommonTraceProperties.class)
@ConditionalOnProperty(prefix = "quickkart.trace", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TraceIdFilter extends OncePerRequestFilter {

    public static final String MDC_TRACE_ID_KEY = "traceId";

    private final CommonTraceProperties properties;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String headerName = StringUtils.hasText(properties.getHeaderName())
                ? properties.getHeaderName()
                : "X-Trace-Id";
        String incomingTraceId = request.getHeader(headerName);
        String traceId = StringUtils.hasText(incomingTraceId)
                ? incomingTraceId.trim()
                : generateTraceId();

        MDC.put(MDC_TRACE_ID_KEY, traceId);
        response.setHeader(headerName, traceId);

        long startNanos = System.nanoTime();
        String method = request.getMethod();
        String uri = request.getRequestURI();
        boolean quietAsset = isQuietPath(uri);

        if (quietAsset) {
            log.debug("--> {} {}", method, uri);
        } else {
            log.info("--> {} {}", method, uri);
        }

        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
            int status = response.getStatus();
            if (quietAsset) {
                log.debug("<-- {} {} status={} durationMs={}", method, uri, status, durationMs);
            } else {
                log.info("<-- {} {} status={} durationMs={}", method, uri, status, durationMs);
            }
            MDC.remove(MDC_TRACE_ID_KEY);
        }
    }

    private String generateTraceId() {
        String raw = UUID.randomUUID().toString().replace("-", "");
        int len = Math.max(8, Math.min(properties.getIdLength(), raw.length()));
        return raw.substring(0, len);
    }

    private boolean isQuietPath(String uri) {
        return properties.getQuietLogPrefixes().stream().anyMatch(uri::startsWith);
    }
}
