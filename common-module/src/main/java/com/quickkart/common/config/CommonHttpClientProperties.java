package com.quickkart.common.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Externalized HTTP timeout settings for synchronous RestClient calls.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "quickkart.http")
public class CommonHttpClientProperties {

    private Duration connectTimeout;
    private Duration readTimeout;
}
