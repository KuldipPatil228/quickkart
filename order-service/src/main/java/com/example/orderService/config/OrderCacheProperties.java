package com.example.orderService.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds order-service cache names and keys from application.yaml.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "quickkart.order-cache")
public class OrderCacheProperties {

    private String itemCache;
    private String listCache;
    private String listKey;
}
