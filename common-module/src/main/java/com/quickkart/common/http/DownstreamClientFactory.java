package com.quickkart.common.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quickkart.common.config.CommonHttpClientProperties;
import com.quickkart.common.errorResponse.ErrorResponse;
import com.quickkart.common.exception.ApiException;
import com.quickkart.resources.HttpCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Factory for creating declarative @HttpExchange clients with timeouts, traceId propagation, and ApiException mapping.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(CommonHttpClientProperties.class)
public class DownstreamClientFactory {

    private final ObjectMapper objectMapper;
    private final CommonHttpClientProperties httpProperties;
    private final TraceIdClientInterceptor traceIdInterceptor;

    public <T> T createClient(String baseUrl, Class<T> clientType) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        if (httpProperties.getConnectTimeout() != null) {
            requestFactory.setConnectTimeout(httpProperties.getConnectTimeout());
        } else {
            requestFactory.setConnectTimeout(Duration.ofSeconds(3));
        }
        if (httpProperties.getReadTimeout() != null) {
            requestFactory.setReadTimeout(httpProperties.getReadTimeout());
        } else {
            requestFactory.setReadTimeout(Duration.ofSeconds(5));
        }

        RestClient restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(traceIdInterceptor)
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) ->
                        throwMappedApiException(request.getURI().toString(), response))
                .build();

        RestClientAdapter adapter = RestClientAdapter.create(restClient);
        return HttpServiceProxyFactory.builderFor(adapter)
                .build()
                .createClient(clientType);
    }

    private void throwMappedApiException(String url, ClientHttpResponse response) throws IOException {
        HttpStatus status = HttpStatus.resolve(response.getStatusCode().value());
        HttpStatus resolvedStatus = status != null ? status : HttpStatus.INTERNAL_SERVER_ERROR;
        String rawBody = StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8);

        String errorCode = resolvedStatus.is5xxServerError() ? HttpCode.SERVICE_UNAVAILABLE : HttpCode.BAD_REQUEST;
        String message = "Downstream request failed with status " + resolvedStatus.value();

        if (StringUtils.hasText(rawBody)) {
            try {
                ErrorResponse parsed = objectMapper.readValue(rawBody, ErrorResponse.class);
                if (StringUtils.hasText(parsed.getErrorCode())) {
                    errorCode = parsed.getErrorCode();
                }
                if (StringUtils.hasText(parsed.getMessage())) {
                    message = parsed.getMessage();
                }
            } catch (IOException ex) {
                log.debug("Could not parse downstream error JSON from url={}", url);
            }
        }

        log.warn("Downstream HTTP error url={} status={} code={} message={}",
                url, resolvedStatus.value(), errorCode, message);
        if (resolvedStatus.is5xxServerError()) {
            throw new IllegalStateException(
                    "Downstream server error status=" + resolvedStatus.value() + " code=" + errorCode + " message=" + message);
        }
        throw new ApiException(resolvedStatus, errorCode, message);
    }
}
