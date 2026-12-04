package com.quickkart.common.http;

import com.quickkart.common.config.CommonTraceProperties;
import com.quickkart.common.filter.TraceIdFilter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;

/**
 * Propagates the current request traceId to downstream services via HTTP header.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(CommonTraceProperties.class)
public class TraceIdClientInterceptor implements ClientHttpRequestInterceptor {

    private final CommonTraceProperties traceProperties;

    @Override
    public ClientHttpResponse intercept(HttpRequest request,
                                        byte[] body,
                                        ClientHttpRequestExecution execution) throws IOException {
        String traceId = MDC.get(TraceIdFilter.MDC_TRACE_ID_KEY);
        String headerName = StringUtils.hasText(traceProperties.getHeaderName())
                ? traceProperties.getHeaderName()
                : "X-Trace-Id";

        if (StringUtils.hasText(traceId)) {
            request.getHeaders().set(headerName, traceId);
        }

        log.debug("Outbound HTTP {} {}", request.getMethod(), request.getURI());
        return execution.execute(request, body);
    }
}
