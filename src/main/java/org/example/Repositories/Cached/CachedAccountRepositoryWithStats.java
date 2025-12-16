package org.example.Repositories.Cached;

import com.fasterxml.jackson.databind.module.SimpleModule;
import org.bson.types.ObjectId;
import org.example.Cache.AccountTypeAdapter;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.CacheStatistics;
import org.example.Cache.RedisSerializer;
import org.example.Config.RedisConnectionManager;
import org.example.Entities.Account;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.Interfaces.MongoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Properties;

/**
 * Enhanced CachedAccountRepository with statistics tracking
 * This is a demonstration of how to integrate CacheStatistics
 */
public class CachedAccountRepositoryWithStats implements MongoRepository<Account> {
    private static final Logger logger = LoggerFactory.getLogger(CachedAccountRepositoryWithStats.class);
    private final MongoAccountRepository mongoRepository;
    private final RedisConnectionManager redisManager;
    private final RedisSerializer serializer;
    private final int ttl;
    private final CacheStatistics statistics;

    public CachedAccountRepositoryWithStats(MongoAccountRepository mongoRepository,
                                            RedisConnectionManager redisManager) {
        this(mongoRepository, redisManager, false);
    }

    public CachedAccountRepositoryWithStats(MongoAccountRepository mongoRepository,
                                            RedisConnectionManager redisManager,
                                            boolean trackKeyStats) {
        this.mongoRepository = mongoRepository;
        this.redisManager = redisManager;
        this.serializer = new RedisSerializer();

        // Register Account type adapter for polymorphic deserialization
        SimpleModule module = new SimpleModule();
        module.addDeserializer(Account.class, new AccountTypeAdapter());
        this.serializer.getObjectMapper().registerModule(module);

        this.ttl = loadTtl();
        this.statistics = new CacheStatistics("AccountCache", trackKeyStats);

        logger.info("CachedAccountRepositoryWithStats initialized with statistics tracking");
    }

    private int loadTtl() {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("redis.properties")) {
            if (input != null) {
                properties.load(input);
                return Integer.parseInt(properties.getProperty("cache.ttl.account", "3600"));
            }
        } catch (IOException | NumberFormatException e) {
            logger.warn("Could not load TTL from properties, using default: {}", e.getMessage());
        }
        return 3600;
    }

    @Override
    public void create(Account account) {
        mongoRepository.create(account);

        // Cache by ID and email after successful insert
        try (Jedis jedis = redisManager.getConnection(true)) {
            String json = serializer.serialize(account);
            jedis.setex(CacheKeyBuilder.accountById(account.getId()), ttl, json);
            jedis.setex(CacheKeyBuilder.accountByEmail(account.getEmail()), ttl, json);

            statistics.recordWrite(CacheKeyBuilder.accountById(account.getId()));
            statistics.recordWrite(CacheKeyBuilder.accountByEmail(account.getEmail()));

            logger.debug("Cached account {} by ID and email", account.getId());
        } catch (Exception e) {
            statistics.recordError();
            logger.warn("Failed to cache account after create: {}", e.getMessage());
        }
    }

    @Override
    public Account getById(ObjectId id) {
        String key = CacheKeyBuilder.accountById(id);
        long startTime = System.nanoTime();

        // Try cache first
        try (Jedis jedis = redisManager.getConnection()) {
            String cached = jedis.get(key);
            if (cached != null) {
                long elapsed = System.nanoTime() - startTime;
                statistics.recordHit(key, elapsed);
                logger.debug("Cache HIT for account ID: {} ({} μs)", id, elapsed / 1000);
                return serializer.deserialize(cached, Account.class);
            }
        } catch (Exception e) {
            statistics.recordError();
            logger.warn("Redis error on getById, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss - query MongoDB
        logger.debug("Cache MISS for account ID: {}", id);
        Account account = mongoRepository.getById(id);

        long elapsed = System.nanoTime() - startTime;
        statistics.recordMiss(key, elapsed);

        if (account != null) {
            cacheAccount(account);
        }
        return account;
    }

    public Account getByEmail(String email) {
        String key = CacheKeyBuilder.accountByEmail(email);
        long startTime = System.nanoTime();

        // Try cache first
        try (Jedis jedis = redisManager.getConnection()) {
            String cached = jedis.get(key);
            if (cached != null) {
                long elapsed = System.nanoTime() - startTime;
                statistics.recordHit(key, elapsed);
                logger.debug("Cache HIT for account email: {} ({} μs)", email, elapsed / 1000);
                return serializer.deserialize(cached, Account.class);
            }
        } catch (Exception e) {
            statistics.recordError();
            logger.warn("Redis error on getByEmail, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss - query MongoDB
        logger.debug("Cache MISS for account email: {}", email);
        Account account = mongoRepository.getByEmail(email);

        long elapsed = System.nanoTime() - startTime;
        statistics.recordMiss(key, elapsed);

        if (account != null) {
            cacheAccount(account);
        }
        return account;
    }

    public Account getByUsername(String username) {
        // Don't cache username lookups - query MongoDB directly
        Account account = mongoRepository.getByUsername(username);
        if (account != null) {
            cacheAccount(account);
        }
        return account;
    }

    @Override
    public List<Account> getAll() {
        // Don't cache getAll queries - too dynamic
        return mongoRepository.getAll();
    }

    @Override
    public boolean update(Account account) {
        boolean success = mongoRepository.update(account);
        if (success) {
            invalidateAccount(account.getId(), account.getEmail());
        }
        return success;
    }

    @Override
    public boolean delete(ObjectId id) {
        // Get account to find email before deletion
        Account account = mongoRepository.getById(id);
        String email = account != null ? account.getEmail() : null;

        boolean success = mongoRepository.delete(id);
        if (success) {
            invalidateAccount(id, email);
        }
        return success;
    }

    public boolean addBoardIdToAccount(ObjectId accountId, ObjectId boardId) {
        boolean success = mongoRepository.addBoardIdToAccount(accountId, boardId);
        if (success) {
            invalidateAccountById(accountId);
        }
        return success;
    }

    public boolean removeBoardIdFromAccount(ObjectId accountId, ObjectId boardId) {
        boolean success = mongoRepository.removeBoardIdFromAccount(accountId, boardId);
        if (success) {
            invalidateAccountById(accountId);
        }
        return success;
    }

    public boolean addPostIdToAccount(ObjectId accountId, ObjectId postId) {
        boolean success = mongoRepository.addPostIdToAccount(accountId, postId);
        if (success) {
            invalidateAccountById(accountId);
        }
        return success;
    }

    public boolean removePostIdFromAccount(ObjectId accountId, ObjectId postId) {
        boolean success = mongoRepository.removePostIdFromAccount(accountId, postId);
        if (success) {
            invalidateAccountById(accountId);
        }
        return success;
    }

    public boolean addCommentIdToAccount(ObjectId accountId, ObjectId commentId) {
        boolean success = mongoRepository.addCommentIdToAccount(accountId, commentId);
        if (success) {
            invalidateAccountById(accountId);
        }
        return success;
    }

    public boolean removeCommentIdFromAccount(ObjectId accountId, ObjectId commentId) {
        boolean success = mongoRepository.removeCommentIdFromAccount(accountId, commentId);
        if (success) {
            invalidateAccountById(accountId);
        }
        return success;
    }

    private void cacheAccount(Account account) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            String json = serializer.serialize(account);
            jedis.setex(CacheKeyBuilder.accountById(account.getId()), ttl, json);
            jedis.setex(CacheKeyBuilder.accountByEmail(account.getEmail()), ttl, json);

            statistics.recordWrite(CacheKeyBuilder.accountById(account.getId()));
            statistics.recordWrite(CacheKeyBuilder.accountByEmail(account.getEmail()));

            logger.debug("Cached account {} by ID and email", account.getId());
        } catch (Exception e) {
            statistics.recordError();
            logger.warn("Failed to cache account: {}", e.getMessage());
        }
    }

    private void invalidateAccount(ObjectId id, String email) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            if (id != null) {
                jedis.del(CacheKeyBuilder.accountById(id));
                statistics.recordEviction(CacheKeyBuilder.accountById(id));
            }
            if (email != null) {
                jedis.del(CacheKeyBuilder.accountByEmail(email));
                statistics.recordEviction(CacheKeyBuilder.accountByEmail(email));
            }
            logger.debug("Invalidated cache for account ID: {} and email: {}", id, email);
        } catch (Exception e) {
            statistics.recordError();
            logger.warn("Failed to invalidate account cache: {}", e.getMessage());
        }
    }

    private void invalidateAccountById(ObjectId id) {
        try (Jedis jedis = redisManager.getConnection()) {
            String key = CacheKeyBuilder.accountById(id);
            String cached = jedis.get(key);
            if (cached != null) {
                Account account = serializer.deserialize(cached, Account.class);
                if (account != null) {
                    invalidateAccount(id, account.getEmail());
                    return;
                }
            }
            // If not in cache, just delete by ID
            jedis.del(key);
            statistics.recordEviction(key);
            logger.debug("Invalidated cache for account ID: {}", id);
        } catch (Exception e) {
            statistics.recordError();
            logger.warn("Failed to invalidate account cache: {}", e.getMessage());
        }
    }

    /**
     * Get cache statistics
     */
    public CacheStatistics getStatistics() {
        return statistics;
    }

    /**
     * Print statistics report to log
     */
    public void logStatistics() {
        statistics.logReport();
    }

    /**
     * Reset statistics
     */
    public void resetStatistics() {
        statistics.reset();
    }

    public MongoAccountRepository getMongoRepository() {
        return mongoRepository;
    }
}