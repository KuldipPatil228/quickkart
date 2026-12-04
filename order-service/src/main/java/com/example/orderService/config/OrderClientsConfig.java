package com.example.orderService.config;

import com.example.orderService.client.ProductClient;
import com.example.orderService.client.UserClient;
import com.quickkart.common.http.DownstreamClientFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures declarative HTTP clients for downstream services.
 */
@Configuration
@EnableConfigurationProperties({OrderClientProperties.class, OrderCacheProperties.class})
public class OrderClientsConfig {

    @Bean
    public UserClient userClient(DownstreamClientFactory factory, OrderClientProperties properties) {
        return factory.createClient(properties.getUserServiceUrl(), UserClient.class);
    }

    @Bean
    public ProductClient productClient(DownstreamClientFactory factory, OrderClientProperties properties) {
        return factory.createClient(properties.getProductServiceUrl(), ProductClient.class);
    }
}
