package com.zc.mybackcrud.shiro.redis;

import lombok.extern.slf4j.Slf4j;
import org.apache.shiro.cache.Cache;
import org.apache.shiro.cache.CacheException;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
public class RedisCache<K, V> implements Cache<K, V> {

    private final RedisTemplate<String, Object> redisTemplate;
    private final String keyPrefix;
    private final Duration expire;

    public RedisCache(RedisTemplate<String, Object> redisTemplate, String keyPrefix, Duration expire) {
        this.redisTemplate = redisTemplate;
        this.keyPrefix = keyPrefix;
        this.expire = expire;
    }

    private String toKey(K key) {
        return keyPrefix + key;
    }

    private ScanOptions scanOptions() {
        return ScanOptions.scanOptions().match(keyPrefix + "*").count(100).build();
    }

    @Override
    @SuppressWarnings("unchecked")
    public V get(K key) throws CacheException {
        if (key == null) return null;
        String redisKey = toKey(key);
        V value = (V) redisTemplate.opsForValue().get(redisKey);
        log.info("【Redis 授权缓存-查询】key={}, {}", redisKey, value != null ? "命中缓存 ✅" : "未命中 ❌（将回源查库）");
        return value;
    }

    @Override
    public V put(K key, V value) throws CacheException {
        if (key == null || value == null) return null;
        String redisKey = toKey(key);
        redisTemplate.opsForValue().set(redisKey, value, expire);
        log.info("【Redis 授权缓存-写入】key={}, expire={}分钟", redisKey, expire.toMinutes());
        return value;
    }

    @Override
    @SuppressWarnings("unchecked")
    public V remove(K key) throws CacheException {
        if (key == null) return null;
        String redisKey = toKey(key);
        Object old = redisTemplate.opsForValue().get(redisKey);
        redisTemplate.delete(redisKey);
        log.info("【Redis 授权缓存-清除】key={}", redisKey);
        return (V) old;
    }

    @Override
    public void clear() throws CacheException {
        List<String> toDelete = new ArrayList<>();
        try (Cursor<String> cursor = redisTemplate.scan(scanOptions())) {
            while (cursor.hasNext()) toDelete.add(cursor.next());
        }
        if (!toDelete.isEmpty()) redisTemplate.delete(toDelete);
    }

    @Override
    public int size() {
        return keys().size();
    }

    @Override
    @SuppressWarnings("unchecked")
    public Set<K> keys() {
        Set<K> result = new HashSet<>();
        try (Cursor<String> cursor = redisTemplate.scan(scanOptions())) {
            while (cursor.hasNext()) {
                String k = cursor.next();
                result.add((K) k.substring(keyPrefix.length()));
            }
        }
        return result;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Collection<V> values() {
        Collection<V> result = new ArrayList<>();
        try (Cursor<String> cursor = redisTemplate.scan(scanOptions())) {
            while (cursor.hasNext()) {
                Object v = redisTemplate.opsForValue().get(cursor.next());
                if (v != null) result.add((V) v);
            }
        }
        return result;
    }
}