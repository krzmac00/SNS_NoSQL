package org.example.Repositories.Cached;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.JsonSerializer;
import org.example.Cache.RedisJsonOperations;
import org.example.Entities.Account;
import org.example.Repositories.Interfaces.IAccountJsonRepository;
import org.example.Repositories.Interfaces.IAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

public class CachedAccountRepository implements IAccountRepository, IAccountJsonRepository {
    private static final Logger logger = LoggerFactory.getLogger(CachedAccountRepository.class);

    private final IAccountRepository delegate;
    private final RedisJsonOperations redis;
    private final long ttlSeconds;

    public CachedAccountRepository(IAccountRepository delegate, RedisJsonOperations redis) {
        this(delegate, redis, 3600);
    }

    public CachedAccountRepository(IAccountRepository delegate, RedisJsonOperations redis, long ttlSeconds) {
        this.delegate = delegate;
        this.redis = redis;
        this.ttlSeconds = ttlSeconds;
    }

    @Override
    public void create(Account account) {
        delegate.create(account);

        if (account.getId() != null) {
            cacheAccount(account);
            invalidateListCaches();
        }
    }

    @Override
    public Account getById(ObjectId id) {
        String key = CacheKeyBuilder.accountById(id);

        Optional<Account> cached = redis.jsonGet(key, Account.class);
        if (cached.isPresent()) {
            logger.debug("Cache HIT for account {}", id);
            return cached.get();
        }

        logger.debug("Cache MISS for account {}", id);
        Account account = delegate.getById(id);

        if (account != null) {
            cacheAccount(account);
        }

        return account;
    }

    @Override
    public Account getByEmail(String email) {
        String key = CacheKeyBuilder.accountByEmail(email);

        Optional<String> cachedIdRef = redis.jsonGet(key, String.class);
        if (cachedIdRef.isPresent()) {
            logger.debug("Cache HIT for account by email {}", email);
            return getById(new ObjectId(cachedIdRef.get()));
        }

        logger.debug("Cache MISS for account by email {}", email);
        Account account = delegate.getByEmail(email);
        if (account != null) {
            cacheAccount(account);
            redis.jsonSet(key, account.getId().toHexString(), ttlSeconds);
        }

        return account;
    }

    @Override
    public Account getByUsername(String username) {
        String key = CacheKeyBuilder.accountByUsername(username);

        Optional<String> cachedIdRef = redis.jsonGet(key, String.class);
        if (cachedIdRef.isPresent()) {
            logger.debug("Cache HIT for account by username {}", username);
            return getById(new ObjectId(cachedIdRef.get()));
        }

        logger.debug("Cache MISS for account by username {}", username);
        Account account = delegate.getByUsername(username);
        if (account != null) {
            cacheAccount(account);
            redis.jsonSet(key, account.getId().toHexString(), ttlSeconds);
        }

        return account;
    }

    @Override
    public List<Account> getAll() {
        List<Account> accounts = delegate.getAll();

        for (Account account : accounts) {
            cacheAccount(account);
        }

        return accounts;
    }

    @Override
    public boolean update(Account account) {
        boolean success = delegate.update(account);

        if (success) {
            cacheAccount(account);
        }

        return success;
    }

    @Override
    public boolean delete(ObjectId id) {
        Account account = getById(id);

        boolean success = delegate.delete(id);

        if (success && account != null) {
            invalidateAccount(account);
        }

        return success;
    }

    @Override
    public boolean addBoardIdToAccount(ObjectId accountId, ObjectId boardId) {
        boolean success = delegate.addBoardIdToAccount(accountId, boardId);

        if (success) {
            // Invalidate cache - next read will refresh with updated data
            refreshCache(accountId);
        }

        return success;
    }

    @Override
    public boolean removeBoardIdFromAccount(ObjectId accountId, ObjectId boardId) {
        boolean success = delegate.removeBoardIdFromAccount(accountId, boardId);

        if (success) {
            refreshCache(accountId);
        }

        return success;
    }

    @Override
    public boolean addPostIdToAccount(ObjectId accountId, ObjectId postId) {
        boolean success = delegate.addPostIdToAccount(accountId, postId);

        if (success) {
            // Invalidate cache - next read will refresh with updated data
            refreshCache(accountId);
        }

        return success;
    }

    @Override
    public boolean removePostIdFromAccount(ObjectId accountId, ObjectId postId) {
        boolean success = delegate.removePostIdFromAccount(accountId, postId);

        if (success) {
            refreshCache(accountId);
        }

        return success;
    }

    @Override
    public boolean addCommentIdToAccount(ObjectId accountId, ObjectId commentId) {
        boolean success = delegate.addCommentIdToAccount(accountId, commentId);

        if (success) {
            // Invalidate cache - next read will refresh with updated data
            refreshCache(accountId);
        }

        return success;
    }

    @Override
    public boolean removeCommentIdFromAccount(ObjectId accountId, ObjectId commentId) {
        boolean success = delegate.removeCommentIdFromAccount(accountId, commentId);

        if (success) {
            refreshCache(accountId);
        }

        return success;
    }

    private void cacheAccount(Account account) {
        if (!redis.isAvailable()) return;

        String key = CacheKeyBuilder.accountById(account.getId());
        redis.jsonSet(key, account, ttlSeconds);
    }

    private void invalidateAccount(Account account) {
        redis.jsonDel(CacheKeyBuilder.accountById(account.getId()));
        redis.jsonDel(CacheKeyBuilder.accountByEmail(account.getEmail()));
        redis.jsonDel(CacheKeyBuilder.accountByUsername(account.getUsername()));
    }

    private void invalidateListCaches() {
        redis.jsonDel(CacheKeyBuilder.allAccounts());
    }

    private void refreshCache(ObjectId accountId) {
        redis.jsonDel(CacheKeyBuilder.accountById(accountId));
    }

    // IAccountJsonRepository implementation

    @Override
    public Optional<String> getByIdAsJson(ObjectId id) {
        String key = CacheKeyBuilder.accountById(id);

        Optional<String> cached = redis.jsonGetRaw(key);
        if (cached.isPresent()) {
            logger.debug("Raw JSON cache HIT for account {}", id);
            return cached;
        }

        logger.debug("Raw JSON cache MISS for account {}", id);
        Account account = delegate.getById(id);
        if (account == null) {
            return Optional.empty();
        }

        // Serialize once, cache and return directly (no double-read)
        try {
            String json = JsonSerializer.serialize(account);
            redis.jsonSet(key, account, ttlSeconds);
            return Optional.of(json);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize account {}: {}", id, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public Optional<String> getByEmailAsJson(String email) {
        String idKey = CacheKeyBuilder.accountByEmail(email);

        Optional<String> cachedIdRef = redis.jsonGetRaw(idKey);
        if (cachedIdRef.isPresent()) {
            String idStr = cachedIdRef.get().replace("\"", "");
            return getByIdAsJson(new ObjectId(idStr));
        }

        Account account = delegate.getByEmail(email);
        if (account == null) {
            return Optional.empty();
        }

        // Serialize once, cache and return directly (no double-read)
        try {
            String json = JsonSerializer.serialize(account);
            String key = CacheKeyBuilder.accountById(account.getId());
            redis.jsonSet(key, account, ttlSeconds);
            redis.jsonSet(idKey, account.getId().toHexString(), ttlSeconds);
            return Optional.of(json);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize account by email {}: {}", email, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public Optional<String> getByUsernameAsJson(String username) {
        String idKey = CacheKeyBuilder.accountByUsername(username);

        Optional<String> cachedIdRef = redis.jsonGetRaw(idKey);
        if (cachedIdRef.isPresent()) {
            String idStr = cachedIdRef.get().replace("\"", "");
            return getByIdAsJson(new ObjectId(idStr));
        }

        Account account = delegate.getByUsername(username);
        if (account == null) {
            return Optional.empty();
        }

        // Serialize once, cache and return directly (no double-read)
        try {
            String json = JsonSerializer.serialize(account);
            String key = CacheKeyBuilder.accountById(account.getId());
            redis.jsonSet(key, account, ttlSeconds);
            redis.jsonSet(idKey, account.getId().toHexString(), ttlSeconds);
            return Optional.of(json);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize account by username {}: {}", username, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public String getAllAsJson() {
        List<Account> accounts = delegate.getAll();

        for (Account account : accounts) {
            String key = CacheKeyBuilder.accountById(account.getId());
            redis.jsonSet(key, account);
        }

        try {
            return JsonSerializer.serialize(accounts);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize accounts list: {}", e.getMessage());
            return "[]";
        }
    }
}
