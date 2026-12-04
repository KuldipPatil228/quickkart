package com.example.orderService.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds downstream service base URLs for synchronous HTTP clients.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "quickkart.clients")
public class OrderClientProperties {

    private String userServiceUrl;
    private String productServiceUrl;
}
