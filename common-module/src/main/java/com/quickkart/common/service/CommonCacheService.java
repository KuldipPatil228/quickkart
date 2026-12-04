package com.quickkart.common.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.function.Supplier;

/**
 * Shared programmatic cache helper so services read cache names and keys from YAML instead of hardcoding annotations.
 */
@Component
@RequiredArgsConstructor
public class CommonCacheService {

    private final ObjectProvider<CacheManager> cacheManagerProvider;

    public <T> T getOrLoad(String cacheName, Object key, Class<T> type, Supplier<T> loader) {
        Cache cache = resolveCache(cacheName);
        if (cache != null) {
            Cache.ValueWrapper wrapper = cache.get(key);
            if (wrapper != null && type.isInstance(wrapper.get())) {
                return type.cast(wrapper.get());
            }
        }
        T value = loader.get();
        if (cache != null && value != null) {
            cache.put(key, value);
        }
        return value;
    }

    @SuppressWarnings("unchecked")
    public <T> List<T> getOrLoadList(String cacheName, Object key, Supplier<List<T>> loader) {
        Cache cache = resolveCache(cacheName);
        if (cache != null) {
            Cache.ValueWrapper wrapper = cache.get(key);
            if (wrapper != null && wrapper.get() instanceof List<?> list) {
                return (List<T>) list;
            }
        }
        List<T> value = loader.get();
        if (cache != null && value != null) {
            cache.put(key, value);
        }
        return value;
    }

    public void put(String cacheName, Object key, Object value) {
        Cache cache = resolveCache(cacheName);
        if (cache != null && value != null) {
            cache.put(key, value);
        }
    }

    public void evict(String cacheName, Object key) {
        Cache cache = resolveCache(cacheName);
        if (cache != null) {
            cache.evict(key);
        }
    }

    public void clear(String cacheName) {
        Cache cache = resolveCache(cacheName);
        if (cache != null) {
            cache.clear();
        }
    }

    private Cache resolveCache(String cacheName) {
        if (!StringUtils.hasText(cacheName)) {
            return null;
        }
        CacheManager cacheManager = cacheManagerProvider.getIfAvailable();
        return cacheManager != null ? cacheManager.getCache(cacheName) : null;
    }
}
