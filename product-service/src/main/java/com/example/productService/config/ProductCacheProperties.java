package com.example.productService.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds product-service cache names and keys from application.yaml so nothing is hardcoded in Java.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "quickkart.product-cache")
public class ProductCacheProperties {

    private String itemCache;
    private String listCache;
    private String listKey;
}
