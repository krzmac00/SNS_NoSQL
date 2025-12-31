package org.example.Cache;

import org.example.Config.IRedisConnectionProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.JedisPooled;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Redis operations using simple SET/GET commands for maximum performance.
 * JSON serialization is handled by Jackson's JsonSerializer.
 */
public class RedisJsonOperations {
    private static final Logger logger = LoggerFactory.getLogger(RedisJsonOperations.class);
    private static final long DEFAULT_TTL_SECONDS = 3600;

    private final IRedisConnectionProvider connectionProvider;

    public RedisJsonOperations(IRedisConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    private JedisPooled getJedis() {
        JedisPooled jedis = connectionProvider.getJedisPooled();
        if (jedis == null) {
            throw new IllegalStateException("JedisPooled not available");
        }
        return jedis;
    }

    /**
     * Store entity as JSON string with TTL using atomic SETEX command.
     */
    public <T> boolean jsonSet(String key, T entity, long ttlSeconds) {
        try {
            JedisPooled jedis = getJedis();
            String json = JsonSerializer.serialize(entity);
            if (ttlSeconds > 0) {
                jedis.setex(key, ttlSeconds, json);  // Atomic SET + TTL
            } else {
                jedis.set(key, json);
            }
            logger.debug("Cached entity at key: {}", key);
            return true;
        } catch (Exception e) {
            logger.error("Failed to set JSON at key {}: {}", key, e.getMessage());
            return false;
        }
    }

    public <T> boolean jsonSet(String key, T entity) {
        return jsonSet(key, entity, DEFAULT_TTL_SECONDS);
    }

    /**
     * Retrieve and deserialize entity from cache.
     */
    public <T> Optional<T> jsonGet(String key, Class<T> clazz) {
        try {
            JedisPooled jedis = getJedis();
            String result = jedis.get(key);
            if (result == null) {
                return Optional.empty();
            }
            T entity = JsonSerializer.deserialize(result, clazz);
            return Optional.ofNullable(entity);
        } catch (Exception e) {
            logger.warn("Failed to get JSON at key {}: {}", key, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Retrieve raw JSON string from cache.
     */
    public Optional<String> jsonGetRaw(String key) {
        try {
            JedisPooled jedis = getJedis();
            String result = jedis.get(key);
            if (result == null) {
                return Optional.empty();
            }
            logger.debug("Retrieved raw JSON at key: {}", key);
            return Optional.of(result);
        } catch (Exception e) {
            logger.warn("Failed to get raw JSON at key {}: {}", key, e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Retrieve multiple raw JSON strings from cache.
     */
    public Map<String, String> jsonGetRawMultiple(String... keys) {
        Map<String, String> results = new HashMap<>();
        try {
            JedisPooled jedis = getJedis();
            for (String key : keys) {
                String result = jedis.get(key);
                if (result != null) {
                    results.put(key, result);
                }
            }
            logger.debug("Retrieved {} raw JSON entries from {} keys", results.size(), keys.length);
        } catch (Exception e) {
            logger.warn("Failed to get raw JSON for multiple keys: {}", e.getMessage());
        }
        return results;
    }

    /**
     * Delete cache entry.
     */
    public boolean jsonDel(String key) {
        try {
            JedisPooled jedis = getJedis();
            jedis.del(key);
            logger.debug("Deleted cache at key: {}", key);
            return true;
        } catch (Exception e) {
            logger.error("Failed to delete JSON at key {}: {}", key, e.getMessage());
            return false;
        }
    }

    /**
     * Check if key exists in cache.
     */
    public boolean exists(String key) {
        try {
            JedisPooled jedis = getJedis();
            return jedis.exists(key);
        } catch (Exception e) {
            logger.warn("Failed to check existence of key {}: {}", key, e.getMessage());
            return false;
        }
    }

    /**
     * Delete all keys matching pattern.
     */
    public int deleteByPattern(String pattern) {
        try {
            JedisPooled jedis = getJedis();
            Set<String> keys = jedis.keys(pattern);
            if (!keys.isEmpty()) {
                jedis.del(keys.toArray(new String[0]));
            }
            logger.debug("Deleted {} keys matching pattern: {}", keys.size(), pattern);
            return keys.size();
        } catch (Exception e) {
            logger.error("Failed to delete keys matching pattern {}: {}", pattern, e.getMessage());
            return 0;
        }
    }

    public boolean isAvailable() {
        return connectionProvider.isHealthy();
    }

    public long getDefaultTtl() {
        return DEFAULT_TTL_SECONDS;
    }
}
