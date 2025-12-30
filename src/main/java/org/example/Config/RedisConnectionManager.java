package org.example.Config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.*;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

public class RedisConnectionManager implements IRedisConnectionProvider {
    private static final Logger logger = LoggerFactory.getLogger(RedisConnectionManager.class);
    private static RedisConnectionManager instance;
    private final JedisPool jedisPool;
    private final JedisSentinelPool jedisSentinelPool;
    private final JedisPooled jedisPooled;
    private final boolean useSentinel;
    private final String readStrategy;

    private RedisConnectionManager() {
        this("redis.properties");
    }

    private RedisConnectionManager(String propertiesFile) {
        Properties properties = loadProperties(propertiesFile);

        this.useSentinel = Boolean.parseBoolean(properties.getProperty("redis.useSentinel", "false"));
        this.readStrategy = properties.getProperty("redis.readStrategy", "master");

        JedisPoolConfig poolConfig = buildPoolConfig(properties);

        if (useSentinel) {
            this.jedisSentinelPool = buildSentinelPool(properties, poolConfig);
            this.jedisPool = null;
            this.jedisPooled = null; // Sentinel mode doesn't use JedisPooled
            logger.info("Redis Sentinel connection established. Master: {}",
                    properties.getProperty("redis.sentinelMaster"));
        } else {
            this.jedisPool = buildDirectPool(properties, poolConfig);
            this.jedisSentinelPool = null;
            ConnectionPoolConfig connectionPoolConfig = buildConnectionPoolConfig(properties);
            this.jedisPooled = buildJedisPooled(properties, connectionPoolConfig);
            logger.info("Redis direct connection established. Host: {}:{}",
                    properties.getProperty("redis.host"),
                    properties.getProperty("redis.port"));
        }
    }

    private JedisPooled buildJedisPooled(Properties properties, ConnectionPoolConfig poolConfig) {
        String host = properties.getProperty("redis.host");
        int port = Integer.parseInt(properties.getProperty("redis.port", "6379"));
        String password = properties.getProperty("redis.password");

        HostAndPort hostAndPort = new HostAndPort(host, port);
        JedisClientConfig clientConfig = DefaultJedisClientConfig.builder()
                .password(password != null && !password.isEmpty() ? password : null)
                .build();

        return new JedisPooled(hostAndPort, clientConfig, poolConfig);
    }

    private ConnectionPoolConfig buildConnectionPoolConfig(Properties properties) {
        ConnectionPoolConfig poolConfig = new ConnectionPoolConfig();
        poolConfig.setMaxTotal(Integer.parseInt(properties.getProperty("redis.maxTotal", "50")));
        poolConfig.setMaxIdle(Integer.parseInt(properties.getProperty("redis.maxIdle", "10")));
        poolConfig.setMinIdle(Integer.parseInt(properties.getProperty("redis.minIdle", "5")));
        poolConfig.setTestOnBorrow(Boolean.parseBoolean(properties.getProperty("redis.testOnBorrow", "true")));
        poolConfig.setTestOnReturn(Boolean.parseBoolean(properties.getProperty("redis.testOnReturn", "false")));
        poolConfig.setTestWhileIdle(Boolean.parseBoolean(properties.getProperty("redis.testWhileIdle", "true")));
        poolConfig.setMinEvictableIdleTime(Duration.ofSeconds(60));
        poolConfig.setTimeBetweenEvictionRuns(Duration.ofSeconds(30));
        poolConfig.setNumTestsPerEvictionRun(3);
        poolConfig.setBlockWhenExhausted(true);
        return poolConfig;
    }

    private Properties loadProperties(String fileName) {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(fileName)) {
            if (input == null) {
                throw new RuntimeException("Unable to find " + fileName);
            }
            properties.load(input);
        } catch (IOException e) {
            throw new RuntimeException("Error loading " + fileName, e);
        }
        return properties;
    }

    private JedisPoolConfig buildPoolConfig(Properties properties) {
        JedisPoolConfig poolConfig = new JedisPoolConfig();
        poolConfig.setMaxTotal(Integer.parseInt(properties.getProperty("redis.maxTotal", "50")));
        poolConfig.setMaxIdle(Integer.parseInt(properties.getProperty("redis.maxIdle", "10")));
        poolConfig.setMinIdle(Integer.parseInt(properties.getProperty("redis.minIdle", "5")));
        poolConfig.setTestOnBorrow(Boolean.parseBoolean(properties.getProperty("redis.testOnBorrow", "true")));
        poolConfig.setTestOnReturn(Boolean.parseBoolean(properties.getProperty("redis.testOnReturn", "false")));
        poolConfig.setTestWhileIdle(Boolean.parseBoolean(properties.getProperty("redis.testWhileIdle", "true")));
        poolConfig.setMinEvictableIdleTime(Duration.ofSeconds(60));
        poolConfig.setTimeBetweenEvictionRuns(Duration.ofSeconds(30));
        poolConfig.setNumTestsPerEvictionRun(3);
        poolConfig.setBlockWhenExhausted(true);
        return poolConfig;
    }

    private JedisPool buildDirectPool(Properties properties, JedisPoolConfig poolConfig) {
        String host = properties.getProperty("redis.host");
        int port = Integer.parseInt(properties.getProperty("redis.port", "6379"));
        int timeout = Integer.parseInt(properties.getProperty("redis.timeout", "2000"));
        int database = Integer.parseInt(properties.getProperty("redis.database", "0"));
        String password = properties.getProperty("redis.password");

        if (password != null && !password.isEmpty()) {
            return new JedisPool(poolConfig, host, port, timeout, password, database);
        } else {
            return new JedisPool(poolConfig, host, port, timeout, null, database);
        }
    }

    private JedisSentinelPool buildSentinelPool(Properties properties, JedisPoolConfig poolConfig) {
        String masterName = properties.getProperty("redis.sentinelMaster");
        String sentinelNodesStr = properties.getProperty("redis.sentinelNodes");
        int timeout = Integer.parseInt(properties.getProperty("redis.timeout", "2000"));
        int database = Integer.parseInt(properties.getProperty("redis.database", "0"));
        String password = properties.getProperty("redis.password");

        // Parse sentinel nodes: "host1:port1,host2:port2,host3:port3"
        Set<String> sentinels = Arrays.stream(sentinelNodesStr.split(","))
                .map(String::trim)
                .collect(Collectors.toSet());

        logger.info("Connecting to Redis Sentinel. Master: {}, Sentinels: {}", masterName, sentinels);

        if (password != null && !password.isEmpty()) {
            return new JedisSentinelPool(masterName, sentinels, poolConfig, timeout, password, database);
        } else {
            return new JedisSentinelPool(masterName, sentinels, poolConfig, timeout, null, database);
        }
    }

    public static synchronized RedisConnectionManager getInstance() {
        if (instance == null) {
            instance = new RedisConnectionManager();
        }
        return instance;
    }

    public static synchronized RedisConnectionManager getInstance(String propertiesFile) {
        if (instance == null) {
            instance = new RedisConnectionManager(propertiesFile);
        }
        return instance;
    }

    public static synchronized void resetInstance() {
        if (instance != null) {
            instance.close();
            instance = null;
        }
    }

    /**
     * Get a Redis connection from the pool.
     * For write operations, always connects to master.
     * For read operations, behavior depends on readStrategy:
     * - "master": Always read from master
     * - "replica-preferred": Try to read from replica, fallback to master
     */
    public Jedis getConnection() {
        return getConnection(false);
    }

    /**
     * Get a Redis connection with explicit read/write intent.
     * @param forWrite If true, always returns master connection. If false, respects readStrategy.
     */
    public Jedis getConnection(boolean forWrite) {
        try {
            if (useSentinel) {
                Jedis jedis = jedisSentinelPool.getResource();

                // For reads, try to use replica if strategy allows
                if (!forWrite && "replica-preferred".equals(readStrategy)) {
                    // Jedis Sentinel automatically handles replica reads if configured
                    // For now, we use the master for consistency
                    // In production, you'd configure read replicas separately
                }

                return jedis;
            } else {
                return jedisPool.getResource();
            }
        } catch (Exception e) {
            logger.error("Failed to get Redis connection: {}", e.getMessage());
            throw e;
        }
    }

    /**
     * Return connection to the pool.
     * @param jedis Connection to return
     */
    public void returnConnection(Jedis jedis) {
        if (jedis != null) {
            jedis.close(); // This returns it to the pool
        }
    }

    /**
     * Check if Redis is healthy and reachable.
     */
    @Override
    public boolean isHealthy() {
        try (Jedis jedis = getConnection()) {
            String response = jedis.ping();
            return "PONG".equals(response);
        } catch (Exception e) {
            logger.warn("Redis health check failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Get information about current master from Sentinel.
     */
    public Map<String, String> getMasterInfo() {
        if (!useSentinel) {
            throw new UnsupportedOperationException("Master info only available in Sentinel mode");
        }

        try (Jedis jedis = getConnection()) {
            // Query sentinel for master info
            return new HashMap<>(); // Simplified - implement based on needs
        } catch (Exception e) {
            logger.error("Failed to get master info: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    /**
     * Close all connections and pools.
     */
    public void close() {
        logger.info("Closing Redis connection manager");
        if (jedisPool != null && !jedisPool.isClosed()) {
            jedisPool.close();
        }
        if (jedisSentinelPool != null && !jedisSentinelPool.isClosed()) {
            jedisSentinelPool.close();
        }
        if (jedisPooled != null) {
            jedisPooled.close();
        }
        logger.info("Redis connection manager closed");
    }

    public boolean isUsingSentinel() {
        return useSentinel;
    }

    public String getReadStrategy() {
        return readStrategy;
    }

    /**
     * Get the JedisPooled instance for JSON operations.
     * Returns null if using Sentinel mode.
     */
    @Override
    public JedisPooled getJedisPooled() {
        return jedisPooled;
    }
}