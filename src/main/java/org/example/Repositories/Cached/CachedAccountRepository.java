package org.example.Repositories.Cached;

import com.fasterxml.jackson.databind.module.SimpleModule;
import org.bson.types.ObjectId;
import org.example.Cache.AccountTypeAdapter;
import org.example.Cache.CacheKeyBuilder;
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

public class CachedAccountRepository implements MongoRepository<Account> {
    private static final Logger logger = LoggerFactory.getLogger(CachedAccountRepository.class);
    private final MongoAccountRepository mongoRepository;
    private final RedisConnectionManager redisManager;
    private final RedisSerializer serializer;
    private final int ttl;

    public CachedAccountRepository(MongoAccountRepository mongoRepository, RedisConnectionManager redisManager) {
        this.mongoRepository = mongoRepository;
        this.redisManager = redisManager;
        this.serializer = new RedisSerializer();

        // Register Account type adapter for polymorphic deserialization
        SimpleModule module = new SimpleModule();
        module.addDeserializer(Account.class, new AccountTypeAdapter());
        this.serializer.getObjectMapper().registerModule(module);

        this.ttl = loadTtl();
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
            logger.debug("Cached account {} by ID and email", account.getId());
        } catch (Exception e) {
            logger.warn("Failed to cache account after create: {}", e.getMessage());
            // Don't throw - MongoDB operation succeeded
        }
    }

    @Override
    public Account getById(ObjectId id) {
        // Try cache first
        try (Jedis jedis = redisManager.getConnection()) {
            String key = CacheKeyBuilder.accountById(id);
            String cached = jedis.get(key);
            if (cached != null) {
                logger.debug("Cache hit for account ID: {}", id);
                return serializer.deserialize(cached, Account.class);
            }
        } catch (Exception e) {
            logger.warn("Redis error on getById, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss or Redis error - query MongoDB
        logger.debug("Cache miss for account ID: {}", id);
        Account account = mongoRepository.getById(id);
        if (account != null) {
            cacheAccount(account);
        }
        return account;
    }

    public Account getByEmail(String email) {
        // Try cache first
        try (Jedis jedis = redisManager.getConnection()) {
            String key = CacheKeyBuilder.accountByEmail(email);
            String cached = jedis.get(key);
            if (cached != null) {
                logger.debug("Cache hit for account email: {}", email);
                return serializer.deserialize(cached, Account.class);
            }
        } catch (Exception e) {
            logger.warn("Redis error on getByEmail, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss or Redis error - query MongoDB
        logger.debug("Cache miss for account email: {}", email);
        Account account = mongoRepository.getByEmail(email);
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
            logger.debug("Cached account {} by ID and email", account.getId());
        } catch (Exception e) {
            logger.warn("Failed to cache account: {}", e.getMessage());
        }
    }

    private void invalidateAccount(ObjectId id, String email) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            if (id != null) {
                jedis.del(CacheKeyBuilder.accountById(id));
            }
            if (email != null) {
                jedis.del(CacheKeyBuilder.accountByEmail(email));
            }
            logger.debug("Invalidated cache for account ID: {} and email: {}", id, email);
        } catch (Exception e) {
            logger.warn("Failed to invalidate account cache: {}", e.getMessage());
        }
    }

    private void invalidateAccountById(ObjectId id) {
        // Get account to find email for invalidation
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
            logger.debug("Invalidated cache for account ID: {}", id);
        } catch (Exception e) {
            logger.warn("Failed to invalidate account cache: {}", e.getMessage());
        }
    }

    public MongoAccountRepository getMongoRepository() {
        return mongoRepository;
    }
}
