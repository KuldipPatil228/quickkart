package com.example.orderService.client;

import com.example.orderService.response.UserSummaryResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

/**
 * Declarative synchronous HTTP client for user-service.
 */
@HttpExchange("/api/users")
public interface UserClient {

    @GetExchange("/{id}")
    UserSummaryResponse getUserById(@PathVariable("id") Long id);
}
