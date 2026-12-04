package com.example.orderService.client;

import com.example.orderService.response.ProductSummaryResponse;
import com.example.orderService.response.UserSummaryResponse;
import com.quickkart.common.exception.ApiException;
import com.quickkart.resources.HttpCode;
import com.quickkart.resources.HttpStatus;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Circuit-breaker-protected gateway around synchronous downstream HTTP calls.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DownstreamGateway {

    private final UserClient userClient;
    private final ProductClient productClient;

    @CircuitBreaker(name = "userService", fallbackMethod = "getUserFallback")
    public UserSummaryResponse getUserById(Long userId) {
        log.debug("Calling user-service to fetch userId={}", userId);
        return userClient.getUserById(userId);
    }

    @CircuitBreaker(name = "productService", fallbackMethod = "reserveStockFallback")
    public ProductSummaryResponse reserveStock(Long productId, Integer quantity) {
        log.debug("Calling product-service to reserve stock productId={} quantity={}", productId, quantity);
        return productClient.reserveStock(productId, quantity);
    }

    @CircuitBreaker(name = "productService", fallbackMethod = "releaseStockFallback")
    public ProductSummaryResponse releaseStock(Long productId, Integer quantity) {
        log.debug("Calling product-service to release stock productId={} quantity={}", productId, quantity);
        return productClient.releaseStock(productId, quantity);
    }

    @SuppressWarnings("unused")
    private UserSummaryResponse getUserFallback(Long userId, Throwable throwable) {
        throw mapFallbackException("user-service", throwable);
    }

    @SuppressWarnings("unused")
    private ProductSummaryResponse reserveStockFallback(Long productId, Integer quantity, Throwable throwable) {
        throw mapFallbackException("product-service", throwable);
    }

    @SuppressWarnings("unused")
    private ProductSummaryResponse releaseStockFallback(Long productId, Integer quantity, Throwable throwable) {
        throw mapFallbackException("product-service", throwable);
    }

    private ApiException mapFallbackException(String serviceName, Throwable throwable) {
        if (throwable instanceof ApiException apiException) {
            return apiException;
        }
        log.error("{} downstream call failed: {}", serviceName, throwable.getMessage(), throwable);
        return new ApiException(
                HttpStatus.SERVICE_UNAVAILABLE,
                HttpCode.SERVICE_UNAVAILABLE,
                serviceName + " is currently unavailable. Please try again later.",
                throwable);
    }
}
