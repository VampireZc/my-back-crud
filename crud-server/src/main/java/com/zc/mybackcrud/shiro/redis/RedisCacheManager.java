package com.zc.mybackcrud.shiro.redis;

import org.apache.shiro.cache.Cache;
import org.apache.shiro.cache.CacheException;
import org.apache.shiro.cache.CacheManager;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

public class RedisCacheManager implements CacheManager {
    private final RedisTemplate<String, Object> redisTemplate;
    private final ConcurrentHashMap<String, Cache> caches = new ConcurrentHashMap<>();

    public RedisCacheManager(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public <K, V> Cache<K, V> getCache(String name) throws CacheException {
        return (Cache<K, V>) caches.computeIfAbsent(
                name,
                n -> new RedisCache<>(redisTemplate, "shiro:cache:" + n + ":", Duration.ofMinutes(30))
        );
    }
}
