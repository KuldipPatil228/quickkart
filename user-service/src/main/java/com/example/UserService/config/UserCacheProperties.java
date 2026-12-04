package com.example.UserService.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds user-service cache names and keys from application.yaml.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "quickkart.user-cache")
public class UserCacheProperties {

    private String itemCache;
    private String listCache;
    private String listKey;
}
