package org.example.Services;

import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoClient;
import org.bson.types.ObjectId;
import org.example.Entities.Account;
import org.example.Entities.Admin;
import org.example.Entities.User;
import org.example.Repositories.Cached.CachedAccountRepository;
import org.example.Services.Interfaces.IAccountService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class AccountService implements IAccountService {
    private static final Logger logger = LoggerFactory.getLogger(AccountService.class);
    private final CachedAccountRepository accountRepository;
    private final MongoClient mongoClient;

    public AccountService(CachedAccountRepository accountRepository, MongoClient mongoClient) {
        this.accountRepository = accountRepository;
        this.mongoClient = mongoClient;
    }

    @Override
    public Optional<Account> createAccount(String email, String password, boolean isAdmin) {
        return createAccount(email.split("@")[0], email, password, isAdmin);
    }

    public Optional<Account> createAccount(String username, String email, String password, boolean isAdmin) {
        try (ClientSession session = mongoClient.startSession()) {
            return session.withTransaction(() -> {
                if (accountRepository.getByEmail(email) != null) {
                    logger.warn("Account with email {} already exists", email);
                    return Optional.<Account>empty();
                }

                Account account = isAdmin ? new Admin(username, email, password) : new User(username, email, password);
                account.setCreatedAt(Instant.now());
                accountRepository.create(account);
                logger.info("Created {} account with id: {}", isAdmin ? "admin" : "user", account.getId());
                return Optional.of(account);
            });
        } catch (Exception e) {
            logger.error("Error creating account: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public boolean deleteAccount(ObjectId accountId) {
        try {
            Account account = accountRepository.getById(accountId);
            if (account == null) {
                logger.warn("Account with id {} not found", accountId);
                return false;
            }

            boolean deleted = accountRepository.delete(accountId);
            if (deleted) {
                logger.info("Deleted account with id: {}", accountId);
            }
            return deleted;
        } catch (Exception e) {
            logger.error("Error deleting account: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean updateAccount(Account account) {
        try {
            Account existingAccount = accountRepository.getById(account.getId());
            if (existingAccount == null) {
                logger.warn("Account with id {} not found", account.getId());
                return false;
            }

            return accountRepository.update(account);
        } catch (Exception e) {
            logger.error("Error updating account: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public Optional<Account> getAccountById(ObjectId accountId) {
        return Optional.ofNullable(accountRepository.getById(accountId));
    }

    @Override
    public Optional<Account> getAccountByEmail(String email) {
        return Optional.ofNullable(accountRepository.getByEmail(email));
    }

    @Override
    public List<Account> getAllAccounts() {
        return accountRepository.getAll();
    }
}
