package org.example.Config;

import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPooled;

public interface IRedisConnectionProvider {
    JedisPooled getJedisPooled();
    boolean isHealthy();
}
