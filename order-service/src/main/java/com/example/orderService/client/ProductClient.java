package com.example.orderService.client;

import com.example.orderService.response.ProductSummaryResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;

/**
 * Declarative synchronous HTTP client for product-service stock operations.
 */
@HttpExchange("/api/products")
public interface ProductClient {

    @PostExchange("/{id}/reserve")
    ProductSummaryResponse reserveStock(@PathVariable("id") Long id, @RequestParam("quantity") Integer quantity);

    @PostExchange("/{id}/release")
    ProductSummaryResponse releaseStock(@PathVariable("id") Long id, @RequestParam("quantity") Integer quantity);
}
