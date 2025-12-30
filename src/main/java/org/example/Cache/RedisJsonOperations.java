package org.example.Cache;

import com.google.gson.JsonParser;
import org.example.Config.IRedisConnectionProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.JedisPooled;
import redis.clients.jedis.json.Path2;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class RedisJsonOperations {
    private static final Logger logger = LoggerFactory.getLogger(RedisJsonOperations.class);
    private static final long DEFAULT_TTL_SECONDS = 3600;
    private static final Path2 ROOT_PATH = Path2.ROOT_PATH;

    private final IRedisConnectionProvider connectionProvider;

    public RedisJsonOperations(IRedisConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    private JedisPooled getJedis() {
        JedisPooled jedis = connectionProvider.getJedisPooled();
        if (jedis == null) {
            throw new IllegalStateException("JedisPooled not available (Sentinel mode not supported for JSON operations)");
        }
        return jedis;
    }

    public <T> boolean jsonSet(String key, T entity, long ttlSeconds) {
        try {
            JedisPooled jedis = getJedis();
            // Serialize with Jackson (preserves ObjectId, polymorphic types, dates)
            String json = JsonSerializer.serialize(entity);
            // Parse to Gson JsonElement so Jedis stores it as proper JSON, not as escaped string
            // This avoids the double-encoding issue with jsonSetWithEscape
            jedis.jsonSet(key, ROOT_PATH, JsonParser.parseString(json));
            if (ttlSeconds > 0) {
                jedis.expire(key, ttlSeconds);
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

    public <T> Optional<T> jsonGet(String key, Class<T> clazz) {
        try {
            JedisPooled jedis = getJedis();
            // Use jsonGetAsPlainString to get JSON without type wrapping
            // Then deserialize with our Jackson ObjectMapper for proper type handling
            Object result = jedis.jsonGet(key, ROOT_PATH);
            if (result == null) {
                return Optional.empty();
            }
            T entity = JsonSerializer.deserialize(result.toString(), clazz);
            return Optional.ofNullable(entity);
        } catch (Exception e) {
            logger.warn("Failed to get JSON at key {}: {}", key, e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<String> jsonGetRaw(String key) {
        try {
            JedisPooled jedis = getJedis();
            Object result = jedis.jsonGet(key, ROOT_PATH);
            if (result == null) {
                return Optional.empty();
            }
            logger.debug("Retrieved raw JSON at key: {}", key);
            return Optional.of(result.toString());
        } catch (Exception e) {
            logger.warn("Failed to get raw JSON at key {}: {}", key, e.getMessage());
            return Optional.empty();
        }
    }

    public Optional<String> jsonGetRaw(String key, String path) {
        try {
            JedisPooled jedis = getJedis();
            Object result = jedis.jsonGet(key, new Path2(path));
            if (result == null) {
                return Optional.empty();
            }
            logger.debug("Retrieved raw JSON at path {} key: {}", path, key);
            return Optional.of(result.toString());
        } catch (Exception e) {
            logger.warn("Failed to get raw JSON at path {} key {}: {}", path, key, e.getMessage());
            return Optional.empty();
        }
    }

    public Map<String, String> jsonGetRawMultiple(String... keys) {
        Map<String, String> results = new HashMap<>();
        try {
            JedisPooled jedis = getJedis();
            for (String key : keys) {
                Object result = jedis.jsonGet(key, ROOT_PATH);
                if (result != null) {
                    results.put(key, result.toString());
                }
            }
            logger.debug("Retrieved {} raw JSON entries from {} keys", results.size(), keys.length);
        } catch (Exception e) {
            logger.warn("Failed to get raw JSON for multiple keys: {}", e.getMessage());
        }
        return results;
    }

    public boolean jsonDel(String key) {
        try {
            JedisPooled jedis = getJedis();
            jedis.jsonDel(key);
            logger.debug("Deleted cache at key: {}", key);
            return true;
        } catch (Exception e) {
            logger.error("Failed to delete JSON at key {}: {}", key, e.getMessage());
            return false;
        }
    }

    public <T> boolean jsonSetPath(String key, String path, T value) {
        try {
            JedisPooled jedis = getJedis();
            String json = JsonSerializer.serialize(value);
            // Parse to Gson JsonElement to avoid double-encoding
            jedis.jsonSet(key, new Path2(path), JsonParser.parseString(json));
            logger.debug("Updated path {} at key: {}", path, key);
            return true;
        } catch (Exception e) {
            logger.error("Failed to set path {} at key {}: {}", path, key, e.getMessage());
            return false;
        }
    }

    public <T> boolean jsonArrAppend(String key, String path, T element) {
        try {
            JedisPooled jedis = getJedis();
            String json = JsonSerializer.serialize(element);
            // Parse to Gson JsonElement to avoid double-encoding
            jedis.jsonArrAppend(key, new Path2(path), JsonParser.parseString(json));
            logger.debug("Appended to array at path {} key: {}", path, key);
            return true;
        } catch (Exception e) {
            logger.error("Failed to append to array at path {} key {}: {}", path, key, e.getMessage());
            return false;
        }
    }

    public boolean jsonNumIncrBy(String key, String path, long value) {
        try {
            JedisPooled jedis = getJedis();
            jedis.jsonNumIncrBy(key, new Path2(path), value);
            logger.debug("Incremented {} at path {} key: {}", value, path, key);
            return true;
        } catch (Exception e) {
            logger.error("Failed to increment at path {} key {}: {}", path, key, e.getMessage());
            return false;
        }
    }

    public boolean exists(String key) {
        try {
            JedisPooled jedis = getJedis();
            return jedis.exists(key);
        } catch (Exception e) {
            logger.warn("Failed to check existence of key {}: {}", key, e.getMessage());
            return false;
        }
    }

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
