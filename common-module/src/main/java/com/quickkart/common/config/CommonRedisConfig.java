package com.quickkart.common.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.databind.jsontype.PolymorphicTypeValidator;
import org.springframework.boot.autoconfigure.cache.RedisCacheManagerBuilderCustomizer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * Shared Redis template and cache manager configuration driven entirely by YAML properties.
 */
@Configuration(proxyBeanMethods = false)
@EnableCaching
@EnableConfigurationProperties(CommonCacheProperties.class)
@ConditionalOnClass({RedisConnectionFactory.class, RedisCacheManagerBuilderCustomizer.class})
@ConditionalOnProperty(prefix = "quickkart.cache", name = "enabled", havingValue = "true")
public class CommonRedisConfig {

    @Bean
    @ConditionalOnMissingBean(name = "redisTemplate")
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory,
                                                       ObjectMapper objectMapper) {
        GenericJackson2JsonRedisSerializer jsonSerializer = createJsonSerializer(objectMapper);
        StringRedisSerializer stringSerializer = new StringRedisSerializer();

        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);
        template.afterPropertiesSet();
        return template;
    }

    @Bean
    public RedisCacheManagerBuilderCustomizer redisCacheManagerBuilderCustomizer(
            ObjectMapper objectMapper,
            CommonCacheProperties properties) {
        if (properties.getDefaultTtl() == null) {
            throw new IllegalStateException(
                    "Missing property 'quickkart.cache.default-ttl'. Import classpath:application-common.yaml or set it in application.yaml.");
        }
        GenericJackson2JsonRedisSerializer jsonSerializer = createJsonSerializer(objectMapper);
        RedisCacheConfiguration defaultConfig = buildCacheConfig(
                jsonSerializer,
                properties.getDefaultTtl(),
                properties.isCacheNullValues(),
                properties.isUseKeyPrefix(),
                properties.getKeyPrefix()
        );

        return builder -> {
            builder.cacheDefaults(defaultConfig);
            for (CommonCacheProperties.CacheSpec spec : properties.getCaches()) {
                if (!StringUtils.hasText(spec.getName())) {
                    continue;
                }
                Duration ttl = spec.getTtl() != null ? spec.getTtl() : properties.getDefaultTtl();
                boolean cacheNulls = spec.getCacheNullValues() != null
                        ? spec.getCacheNullValues()
                        : properties.isCacheNullValues();
                boolean usePrefix = spec.getUseKeyPrefix() != null
                        ? spec.getUseKeyPrefix()
                        : properties.isUseKeyPrefix();
                String prefix = spec.getKeyPrefix() != null
                        ? spec.getKeyPrefix()
                        : properties.getKeyPrefix();

                builder.withCacheConfiguration(
                        spec.getName(),
                        buildCacheConfig(jsonSerializer, ttl, cacheNulls, usePrefix, prefix));
            }
        };
    }

    private GenericJackson2JsonRedisSerializer createJsonSerializer(ObjectMapper objectMapper) {
        PolymorphicTypeValidator ptv = BasicPolymorphicTypeValidator.builder()
                .allowIfBaseType(Object.class)
                .build();

        ObjectMapper cacheMapper = objectMapper.copy();
        cacheMapper.activateDefaultTyping(ptv, ObjectMapper.DefaultTyping.NON_FINAL, JsonTypeInfo.As.PROPERTY);
        return new GenericJackson2JsonRedisSerializer(cacheMapper);
    }

    private RedisCacheConfiguration buildCacheConfig(GenericJackson2JsonRedisSerializer jsonSerializer,
                                                     Duration ttl,
                                                     boolean cacheNullValues,
                                                     boolean useKeyPrefix,
                                                     String keyPrefix) {
        RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .serializeKeysWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(
                        RedisSerializationContext.SerializationPair.fromSerializer(jsonSerializer));

        if (!cacheNullValues) {
            config = config.disableCachingNullValues();
        }
        if (!useKeyPrefix) {
            config = config.disableKeyPrefix();
        } else if (StringUtils.hasText(keyPrefix)) {
            config = config.computePrefixWith(cacheName -> keyPrefix + cacheName + "::");
        }
        return config;
    }
}
