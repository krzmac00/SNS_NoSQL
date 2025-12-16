package org.example.Repositories.Cached;

import com.fasterxml.jackson.core.type.TypeReference;
import org.bson.types.ObjectId;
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
import java.util.*;
import java.util.stream.Collectors;

/**
 * Enhanced CachedAccountRepository with bulk operations caching
 * Implements efficient caching for getAll() and paginated queries
 */
public class BulkCachedAccountRepository implements MongoRepository<Account> {
    private static final Logger logger = LoggerFactory.getLogger(BulkCachedAccountRepository.class);
    private final CachedAccountRepository cachedRepository;
    private final MongoAccountRepository mongoRepository;
    private final RedisConnectionManager redisManager;
    private final RedisSerializer serializer;
    private final int bulkTtl;

    // Cache keys for bulk operations
    private static final String ALL_ACCOUNTS_IDS_KEY = "accounts:all:ids";
    private static final String ALL_ACCOUNTS_VERSION_KEY = "accounts:all:version";

    public BulkCachedAccountRepository(CachedAccountRepository cachedRepository,
                                       RedisConnectionManager redisManager) {
        this.cachedRepository = cachedRepository;
        this.mongoRepository = cachedRepository.getMongoRepository();
        this.redisManager = redisManager;
        this.serializer = new RedisSerializer();
        this.bulkTtl = loadBulkTtl();
    }

    private int loadBulkTtl() {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("redis.properties")) {
            if (input != null) {
                properties.load(input);
                return Integer.parseInt(properties.getProperty("cache.ttl.bulk", "300")); // 5 minutes default
            }
        } catch (IOException | NumberFormatException e) {
            logger.warn("Could not load bulk TTL from properties, using default: {}", e.getMessage());
        }
        return 300;
    }

    @Override
    public void create(Account account) {
        cachedRepository.create(account);
        invalidateBulkCache();
    }

    @Override
    public Account getById(ObjectId id) {
        return cachedRepository.getById(id);
    }

    @Override
    public List<Account> getAll() {
        // Try to get cached list of account IDs
        try (Jedis jedis = redisManager.getConnection()) {
            String cachedIds = jedis.get(ALL_ACCOUNTS_IDS_KEY);

            if (cachedIds != null) {
                logger.debug("Cache HIT for all accounts IDs");

                // Deserialize list of IDs
                List<String> accountIdStrings = serializer.deserialize(
                        cachedIds,
                        new TypeReference<List<String>>() {}
                );

                if (accountIdStrings != null) {
                    // Fetch each account (may come from individual cache or DB)
                    List<Account> accounts = new ArrayList<>();
                    for (String idStr : accountIdStrings) {
                        Account account = cachedRepository.getById(new ObjectId(idStr));
                        if (account != null) {
                            accounts.add(account);
                        }
                    }

                    logger.debug("Retrieved {} accounts via bulk cache", accounts.size());
                    return accounts;
                }
            }
        } catch (Exception e) {
            logger.warn("Redis error on getAll, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss - query MongoDB
        logger.debug("Cache MISS for all accounts");
        List<Account> accounts = mongoRepository.getAll();

        // Cache the list of IDs
        cacheBulkIds(accounts);

        // Also cache individual accounts
        for (Account account : accounts) {
            try {
                cachedRepository.getById(account.getId()); // This will cache if not already cached
            } catch (Exception e) {
                logger.warn("Failed to cache individual account {}: {}", account.getId(), e.getMessage());
            }
        }

        return accounts;
    }

    /**
     * Get paginated results with caching
     * @param page Page number (0-indexed)
     * @param pageSize Number of items per page
     * @return Paginated list of accounts
     */
    public List<Account> getAllPaginated(int page, int pageSize) {
        String cacheKey = "accounts:page:" + page + ":size:" + pageSize;

        try (Jedis jedis = redisManager.getConnection()) {
            String cached = jedis.get(cacheKey);

            if (cached != null) {
                logger.debug("Cache HIT for paginated accounts (page={}, size={})", page, pageSize);
                List<String> accountIdStrings = serializer.deserialize(
                        cached,
                        new TypeReference<List<String>>() {}
                );

                if (accountIdStrings != null) {
                    return accountIdStrings.stream()
                            .map(ObjectId::new)
                            .map(cachedRepository::getById)
                            .filter(Objects::nonNull)
                            .collect(Collectors.toList());
                }
            }
        } catch (Exception e) {
            logger.warn("Redis error on getAllPaginated: {}", e.getMessage());
        }

        // Cache miss - query MongoDB with pagination
        logger.debug("Cache MISS for paginated accounts (page={}, size={})", page, pageSize);
        List<Account> allAccounts = mongoRepository.getAll();

        int start = page * pageSize;
        int end = Math.min(start + pageSize, allAccounts.size());

        if (start >= allAccounts.size()) {
            return Collections.emptyList();
        }

        List<Account> pageAccounts = allAccounts.subList(start, end);

        // Cache the page
        cachePaginatedIds(cacheKey, pageAccounts);

        return pageAccounts;
    }

    /**
     * Get accounts by IDs in bulk (batch fetch with cache)
     * @param ids List of account IDs to fetch
     * @return Map of ObjectId to Account (only found accounts)
     */
    public Map<ObjectId, Account> getByIds(List<ObjectId> ids) {
        Map<ObjectId, Account> result = new HashMap<>();
        List<ObjectId> cacheMisses = new ArrayList<>();

        // Try to get from cache first
        try (Jedis jedis = redisManager.getConnection()) {
            for (ObjectId id : ids) {
                String key = CacheKeyBuilder.accountById(id);
                String cached = jedis.get(key);

                if (cached != null) {
                    try {
                        Account account = serializer.deserialize(cached, Account.class);
                        result.put(id, account);
                    } catch (Exception e) {
                        logger.warn("Failed to deserialize cached account {}: {}", id, e.getMessage());
                        cacheMisses.add(id);
                    }
                } else {
                    cacheMisses.add(id);
                }
            }
        } catch (Exception e) {
            logger.warn("Redis error on bulk getByIds: {}", e.getMessage());
            cacheMisses.addAll(ids);
        }

        logger.debug("Bulk fetch: {} hits, {} misses", result.size(), cacheMisses.size());

        // Fetch cache misses from MongoDB
        if (!cacheMisses.isEmpty()) {
            for (ObjectId id : cacheMisses) {
                Account account = mongoRepository.getById(id);
                if (account != null) {
                    result.put(id, account);
                    // Cache the account
                    try {
                        cachedRepository.create(account);
                    } catch (Exception e) {
                        logger.warn("Failed to cache fetched account {}: {}", id, e.getMessage());
                    }
                }
            }
        }

        return result;
    }

    /**
     * Get total count of accounts (cached)
     */
    public long getCount() {
        String cacheKey = "accounts:count";

        try (Jedis jedis = redisManager.getConnection()) {
            String cached = jedis.get(cacheKey);
            if (cached != null) {
                logger.debug("Cache HIT for account count");
                return Long.parseLong(cached);
            }
        } catch (Exception e) {
            logger.warn("Redis error on getCount: {}", e.getMessage());
        }

        // Cache miss - count from MongoDB
        logger.debug("Cache MISS for account count");
        long count = mongoRepository.getAll().size();

        // Cache the count
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.setex(cacheKey, bulkTtl, String.valueOf(count));
        } catch (Exception e) {
            logger.warn("Failed to cache account count: {}", e.getMessage());
        }

        return count;
    }

    @Override
    public boolean update(Account account) {
        boolean success = cachedRepository.update(account);
        if (success) {
            invalidateBulkCache();
        }
        return success;
    }

    @Override
    public boolean delete(ObjectId id) {
        boolean success = cachedRepository.delete(id);
        if (success) {
            invalidateBulkCache();
        }
        return success;
    }

    /**
     * Cache list of account IDs for bulk operations
     */
    private void cacheBulkIds(List<Account> accounts) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            List<String> accountIds = accounts.stream()
                    .map(a -> a.getId().toHexString())
                    .collect(Collectors.toList());

            String json = serializer.serialize(accountIds);
            jedis.setex(ALL_ACCOUNTS_IDS_KEY, bulkTtl, json);

            // Update version to track changes
            jedis.setex(ALL_ACCOUNTS_VERSION_KEY, bulkTtl, String.valueOf(System.currentTimeMillis()));

            logger.debug("Cached bulk account IDs ({} accounts)", accounts.size());
        } catch (Exception e) {
            logger.warn("Failed to cache bulk account IDs: {}", e.getMessage());
        }
    }

    /**
     * Cache paginated account IDs
     */
    private void cachePaginatedIds(String cacheKey, List<Account> accounts) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            List<String> accountIds = accounts.stream()
                    .map(a -> a.getId().toHexString())
                    .collect(Collectors.toList());

            String json = serializer.serialize(accountIds);
            jedis.setex(cacheKey, bulkTtl, json);

            logger.debug("Cached paginated account IDs ({} accounts) for key: {}", accounts.size(), cacheKey);
        } catch (Exception e) {
            logger.warn("Failed to cache paginated account IDs: {}", e.getMessage());
        }
    }

    /**
     * Invalidate all bulk cache entries
     */
    private void invalidateBulkCache() {
        try (Jedis jedis = redisManager.getConnection(true)) {
            // Delete all accounts list cache
            jedis.del(ALL_ACCOUNTS_IDS_KEY);
            jedis.del(ALL_ACCOUNTS_VERSION_KEY);

            // Delete count cache
            jedis.del("accounts:count");

            // Delete all pagination caches (pattern matching)
            Set<String> paginationKeys = jedis.keys("accounts:page:*");
            if (!paginationKeys.isEmpty()) {
                jedis.del(paginationKeys.toArray(new String[0]));
            }

            logger.debug("Invalidated bulk cache (all accounts, count, and pagination)");
        } catch (Exception e) {
            logger.warn("Failed to invalidate bulk cache: {}", e.getMessage());
        }
    }

    /**
     * Warm up bulk cache
     */
    public void warmBulkCache() {
        logger.info("Warming bulk cache...");
        long startTime = System.currentTimeMillis();

        List<Account> accounts = getAll(); // This will cache the bulk IDs

        long duration = System.currentTimeMillis() - startTime;
        logger.info("Bulk cache warmed with {} accounts in {}ms", accounts.size(), duration);
    }

    // Delegate methods to cachedRepository
    public boolean addBoardIdToAccount(ObjectId accountId, ObjectId boardId) {
        boolean result = cachedRepository.addBoardIdToAccount(accountId, boardId);
        if (result) invalidateBulkCache();
        return result;
    }

    public boolean removeBoardIdFromAccount(ObjectId accountId, ObjectId boardId) {
        boolean result = cachedRepository.removeBoardIdFromAccount(accountId, boardId);
        if (result) invalidateBulkCache();
        return result;
    }

    public boolean addPostIdToAccount(ObjectId accountId, ObjectId postId) {
        boolean result = cachedRepository.addPostIdToAccount(accountId, postId);
        if (result) invalidateBulkCache();
        return result;
    }

    public boolean removePostIdFromAccount(ObjectId accountId, ObjectId postId) {
        boolean result = cachedRepository.removePostIdFromAccount(accountId, postId);
        if (result) invalidateBulkCache();
        return result;
    }

    public boolean addCommentIdToAccount(ObjectId accountId, ObjectId commentId) {
        boolean result = cachedRepository.addCommentIdToAccount(accountId, commentId);
        if (result) invalidateBulkCache();
        return result;
    }

    public boolean removeCommentIdFromAccount(ObjectId accountId, ObjectId commentId) {
        boolean result = cachedRepository.removeCommentIdFromAccount(accountId, commentId);
        if (result) invalidateBulkCache();
        return result;
    }

    public Account getByEmail(String email) {
        return cachedRepository.getByEmail(email);
    }

    public Account getByUsername(String username) {
        return cachedRepository.getByUsername(username);
    }
}