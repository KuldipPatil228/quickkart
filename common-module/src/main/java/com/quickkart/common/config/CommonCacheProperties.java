package com.quickkart.common.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Externalized Redis cache settings bound from application-common.yaml and service application.yaml.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "quickkart.cache")
public class CommonCacheProperties {

    private boolean enabled;
    private Duration defaultTtl;
    private boolean cacheNullValues;
    private boolean useKeyPrefix;
    private String keyPrefix;
    private List<CacheSpec> caches = new ArrayList<>();

    @Getter
    @Setter
    public static class CacheSpec {
        private String name;
        private Duration ttl;
        private Boolean cacheNullValues;
        private Boolean useKeyPrefix;
        private String keyPrefix;
    }
}
