package org.example.Repositories;

import org.bson.types.ObjectId;
import org.example.Entities.Account;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class RedisAccountRepository extends AbstractRedisRepository {
    private static final Logger logger = LoggerFactory.getLogger(RedisAccountRepository.class);
    private static final String CACHE_PREFIX = "account:";
    private static final String EMAIL_INDEX_PREFIX = "account:email:";
    private static final String USERNAME_INDEX_PREFIX = "account:username:";

    private final MongoAccountRepository mongoRepository;

    public RedisAccountRepository(MongoAccountRepository mongoRepository) {
        super();
        this.mongoRepository = mongoRepository;
    }

    public RedisAccountRepository(MongoAccountRepository mongoRepository, String propertiesFile) {
        super(propertiesFile);
        this.mongoRepository = mongoRepository;
    }

    public void create(Account account) {
        mongoRepository.create(account);
        cacheAccount(account);
    }

    public Account getById(ObjectId id) {
        if (id == null) {
            return null;
        }

        String cacheKey = CACHE_PREFIX + id.toHexString();
        Account cached = getFromCache(cacheKey, Account.class);
        if (cached != null) {
            return cached;
        }

        Account account = mongoRepository.getById(id);
        if (account != null) {
            cacheAccount(account);
        }
        return account;
    }

    public Account getByEmail(String email) {
        if (email == null) {
            return null;
        }

        String indexKey = EMAIL_INDEX_PREFIX + email;
        String accountIdStr = getFromCache(indexKey, String.class);
        if (accountIdStr != null) {
            Account cached = getFromCache(CACHE_PREFIX + accountIdStr, Account.class);
            if (cached != null) {
                return cached;
            }
        }

        Account account = mongoRepository.getByEmail(email);
        if (account != null) {
            cacheAccount(account);
            saveToCache(indexKey, account.getId().toHexString(), accountTtl);
        }
        return account;
    }

    public Account getByUsername(String username) {
        if (username == null) {
            return null;
        }

        String indexKey = USERNAME_INDEX_PREFIX + username;
        String accountIdStr = getFromCache(indexKey, String.class);
        if (accountIdStr != null) {
            Account cached = getFromCache(CACHE_PREFIX + accountIdStr, Account.class);
            if (cached != null) {
                return cached;
            }
        }

        Account account = mongoRepository.getByUsername(username);
        if (account != null) {
            cacheAccount(account);
            saveToCache(indexKey, account.getId().toHexString(), accountTtl);
        }
        return account;
    }

    public List<Account> getAll() {
        return mongoRepository.getAll();
    }

    public boolean update(Account account) {
        boolean success = mongoRepository.update(account);
        if (success) {
            invalidateAccount(account);
            cacheAccount(account);
        }
        return success;
    }

    public boolean delete(ObjectId id) {
        Account account = mongoRepository.getById(id);
        boolean success = mongoRepository.delete(id);
        if (success && account != null) {
            invalidateAccount(account);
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
        if (account == null || account.getId() == null) {
            return;
        }
        String cacheKey = CACHE_PREFIX + account.getId().toHexString();
        saveToCache(cacheKey, account, accountTtl);

        if (account.getEmail() != null) {
            saveToCache(EMAIL_INDEX_PREFIX + account.getEmail(), account.getId().toHexString(), accountTtl);
        }
        if (account.getUsername() != null) {
            saveToCache(USERNAME_INDEX_PREFIX + account.getUsername(), account.getId().toHexString(), accountTtl);
        }
    }

    private void invalidateAccount(Account account) {
        if (account == null || account.getId() == null) {
            return;
        }
        invalidateAccountById(account.getId());
        if (account.getEmail() != null) {
            deleteFromCache(EMAIL_INDEX_PREFIX + account.getEmail());
        }
        if (account.getUsername() != null) {
            deleteFromCache(USERNAME_INDEX_PREFIX + account.getUsername());
        }
    }

    private void invalidateAccountById(ObjectId accountId) {
        if (accountId == null) {
            return;
        }
        deleteFromCache(CACHE_PREFIX + accountId.toHexString());
    }

    public void createInCache(Account account) {
        cacheAccount(account);
    }

    public void deleteFromCacheById(ObjectId id) {
        invalidateAccountById(id);
    }

    public MongoAccountRepository getMongoRepository() {
        return mongoRepository;
    }

    public String getByIdAsJson(ObjectId id) {
        if (id == null) {
            return null;
        }
        return getJsonFromCache(CACHE_PREFIX + id.toHexString());
    }
}
