package org.example.Repositories;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.example.Config.ObjectIdModule;
import org.example.Config.RedisConnectionManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisConnectionException;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.Set;

public abstract class AbstractRedisRepository {
    private static final Logger logger = LoggerFactory.getLogger(AbstractRedisRepository.class);

    protected final RedisConnectionManager redisConnectionManager;
    protected final ObjectMapper objectMapper;
    protected final Properties cacheProperties;

    protected final long accountTtl;
    protected final long boardTtl;
    protected final long postTtl;
    protected final long queryTtl;

    protected AbstractRedisRepository() {
        this("redis.properties");
    }

    protected AbstractRedisRepository(String propertiesFile) {
        this.redisConnectionManager = RedisConnectionManager.getInstance(propertiesFile);
        this.objectMapper = createObjectMapper();
        this.cacheProperties = loadCacheProperties(propertiesFile);

        this.accountTtl = Long.parseLong(cacheProperties.getProperty("cache.ttl.account", "3600"));
        this.boardTtl = Long.parseLong(cacheProperties.getProperty("cache.ttl.board", "1800"));
        this.postTtl = Long.parseLong(cacheProperties.getProperty("cache.ttl.post", "900"));
        this.queryTtl = Long.parseLong(cacheProperties.getProperty("cache.ttl.query", "600"));
    }

    private ObjectMapper createObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new ObjectIdModule());
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
        return mapper;
    }

    private Properties loadCacheProperties(String fileName) {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(fileName)) {
            if (input != null) {
                properties.load(input);
            }
        } catch (IOException e) {
            logger.warn("Could not load {}, using defaults: {}", fileName, e.getMessage());
        }
        return properties;
    }

    protected <T> void saveToCache(String key, T entity, long ttlSeconds) {
        try (Jedis jedis = redisConnectionManager.getConnection(true)) {
            String json = objectMapper.writeValueAsString(entity);
            jedis.setex(key, ttlSeconds, json);
        } catch (JedisConnectionException e) {
            logger.warn("Redis connection failed during save, skipping cache: {}", e.getMessage());
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize entity for caching: {}", e.getMessage());
        }
    }

    protected <T> T getFromCache(String key, Class<T> type) {
        try (Jedis jedis = redisConnectionManager.getConnection(false)) {
            String json = jedis.get(key);
            if (json != null) {
                return objectMapper.readValue(json, type);
            }
            return null;
        } catch (JedisConnectionException e) {
            logger.warn("Redis connection failed during get, returning null: {}", e.getMessage());
            return null;
        } catch (JsonProcessingException e) {
            logger.error("Failed to deserialize cached entity: {}", e.getMessage());
            return null;
        }
    }

    protected boolean existsInCache(String key) {
        try (Jedis jedis = redisConnectionManager.getConnection(false)) {
            return jedis.exists(key);
        } catch (JedisConnectionException e) {
            return false;
        }
    }

    protected String getJsonFromCache(String key) {
        try (Jedis jedis = redisConnectionManager.getConnection(false)) {
            return jedis.get(key);
        } catch (JedisConnectionException e) {
            logger.warn("Redis connection failed during JSON get: {}", e.getMessage());
            return null;
        }
    }

    protected void deleteFromCache(String key) {
        try (Jedis jedis = redisConnectionManager.getConnection(true)) {
            jedis.del(key);
        } catch (JedisConnectionException e) {
            logger.warn("Redis connection failed during delete, skipping: {}", e.getMessage());
        }
    }

    protected void clearCacheByPattern(String pattern) {
        try (Jedis jedis = redisConnectionManager.getConnection(true)) {
            Set<String> keys = jedis.keys(pattern);
            if (keys != null && !keys.isEmpty()) {
                jedis.del(keys.toArray(new String[0]));
            }
        } catch (JedisConnectionException e) {
            logger.warn("Redis connection failed during clear, skipping: {}", e.getMessage());
        }
    }

    public void clearAllCache() {
        try (Jedis jedis = redisConnectionManager.getConnection(true)) {
            jedis.flushDB();
        } catch (JedisConnectionException e) {
            logger.warn("Redis connection failed during flush: {}", e.getMessage());
        }
    }

    public boolean isRedisAvailable() {
        return redisConnectionManager.isHealthy();
    }
}
