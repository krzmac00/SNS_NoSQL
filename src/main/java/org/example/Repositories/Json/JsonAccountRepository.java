package org.example.Repositories.Json;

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

public class JsonAccountRepository implements IAccountJsonRepository {
    private static final Logger logger = LoggerFactory.getLogger(JsonAccountRepository.class);

    private final IAccountRepository accountRepository;
    private final RedisJsonOperations redis;

    public JsonAccountRepository(IAccountRepository accountRepository, RedisJsonOperations redis) {
        this.accountRepository = accountRepository;
        this.redis = redis;
    }

    @Override
    public Optional<String> getByIdAsJson(ObjectId id) {
        String key = CacheKeyBuilder.accountById(id);

        Optional<String> cached = redis.jsonGetRaw(key);
        if (cached.isPresent()) {
            logger.debug("Raw JSON cache HIT for account {}", id);
            return cached;
        }

        logger.debug("Raw JSON cache MISS for account {}", id);
        Account account = accountRepository.getById(id);
        if (account == null) {
            return Optional.empty();
        }

        redis.jsonSet(key, account);
        return redis.jsonGetRaw(key);
    }

    @Override
    public Optional<String> getByEmailAsJson(String email) {
        String idKey = CacheKeyBuilder.accountByEmail(email);

        Optional<String> cachedIdRef = redis.jsonGetRaw(idKey);
        if (cachedIdRef.isPresent()) {
            String idStr = cachedIdRef.get().replace("\"", "");
            return getByIdAsJson(new ObjectId(idStr));
        }

        Account account = accountRepository.getByEmail(email);
        if (account == null) {
            return Optional.empty();
        }

        String key = CacheKeyBuilder.accountById(account.getId());
        redis.jsonSet(key, account);
        redis.jsonSet(idKey, account.getId().toHexString());
        return redis.jsonGetRaw(key);
    }

    @Override
    public Optional<String> getByUsernameAsJson(String username) {
        String idKey = CacheKeyBuilder.accountByUsername(username);

        Optional<String> cachedIdRef = redis.jsonGetRaw(idKey);
        if (cachedIdRef.isPresent()) {
            String idStr = cachedIdRef.get().replace("\"", "");
            return getByIdAsJson(new ObjectId(idStr));
        }

        Account account = accountRepository.getByUsername(username);
        if (account == null) {
            return Optional.empty();
        }

        String key = CacheKeyBuilder.accountById(account.getId());
        redis.jsonSet(key, account);
        redis.jsonSet(idKey, account.getId().toHexString());
        return redis.jsonGetRaw(key);
    }

    @Override
    public String getAllAsJson() {
        List<Account> accounts = accountRepository.getAll();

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
