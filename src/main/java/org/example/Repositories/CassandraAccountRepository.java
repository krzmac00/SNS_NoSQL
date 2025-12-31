package org.example.Repositories;

import com.datastax.oss.driver.api.core.CqlSession;
import org.example.Dao.AccountByEmailDao;
import org.example.Dao.AccountDao;
import org.example.Entities.Account;
import org.example.Entities.AccountByEmail;
import org.example.Mappers.SnsMapper;
import org.example.Repositories.Interfaces.IAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public class CassandraAccountRepository implements IAccountRepository {
    private static final Logger logger = LoggerFactory.getLogger(CassandraAccountRepository.class);
    private final CqlSession session;
    private final AccountDao accountDao;
    private final AccountByEmailDao accountByEmailDao;

    public CassandraAccountRepository(CqlSession session) {
        this.session = session;
        SnsMapper mapper = SnsMapper.builder(session).build();
        this.accountDao = mapper.accountDao();
        this.accountByEmailDao = mapper.accountByEmailDao();
    }

    @Override
    public void create(Account account) {
        if (account.getId() == null) {
            account.setId(UUID.randomUUID());
        }
        if (account.getBoardIds() == null) {
            account.setBoardIds(new HashSet<>());
        }
        if (account.getPostIds() == null) {
            account.setPostIds(new HashSet<>());
        }
        if (account.getCommentIds() == null) {
            account.setCommentIds(new HashSet<>());
        }
        // Write to both tables (denormalization)
        accountDao.save(account);
        accountByEmailDao.save(AccountByEmail.fromAccount(account));
        logger.info("Created account with id: {}", account.getId());
    }

    @Override
    public Account getById(UUID id) {
        return accountDao.findById(id);
    }

    @Override
    public Account getByEmail(String email) {
        AccountByEmail abe = accountByEmailDao.findByEmail(email);
        return abe != null ? abe.toAccount() : null;
    }

    @Override
    public List<Account> getAll() {
        List<Account> accounts = new ArrayList<>();
        accountDao.findAll().forEach(accounts::add);
        return accounts;
    }

    @Override
    public boolean update(Account account) {
        try {
            Account existing = accountDao.findById(account.getId());
            if (existing == null) {
                return false;
            }

            // If email changed, delete old email entry and create new
            if (!existing.getEmail().equals(account.getEmail())) {
                AccountByEmail oldEntry = accountByEmailDao.findByEmail(existing.getEmail());
                if (oldEntry != null) {
                    accountByEmailDao.delete(oldEntry);
                }
            }

            // Update both tables
            account.setVersion(existing.getVersion() + 1);
            accountDao.update(account);
            accountByEmailDao.save(AccountByEmail.fromAccount(account));
            return true;
        } catch (Exception e) {
            logger.error("Error updating account: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean delete(UUID id) {
        try {
            Account account = accountDao.findById(id);
            if (account == null) {
                return false;
            }

            // Delete from both tables
            accountDao.delete(account);
            AccountByEmail abe = accountByEmailDao.findByEmail(account.getEmail());
            if (abe != null) {
                accountByEmailDao.delete(abe);
            }
            logger.info("Deleted account with id: {}", id);
            return true;
        } catch (Exception e) {
            logger.error("Error deleting account: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public void addBoardIdToAccount(UUID accountId, UUID boardId) {
        Account account = accountDao.findById(accountId);
        if (account != null) {
            // Add to the set and update
            if (account.getBoardIds() == null) {
                account.setBoardIds(new HashSet<>());
            }
            account.getBoardIds().add(boardId);
            accountDao.update(account);

            // Also update email table
            AccountByEmail abe = accountByEmailDao.findByEmail(account.getEmail());
            if (abe != null) {
                if (abe.getBoardIds() == null) {
                    abe.setBoardIds(new HashSet<>());
                }
                abe.getBoardIds().add(boardId);
                accountByEmailDao.update(abe);
            }
        }
    }

    @Override
    public void removeBoardIdFromAccount(UUID accountId, UUID boardId) {
        Account account = accountDao.findById(accountId);
        if (account != null) {
            // Remove from the set and update
            if (account.getBoardIds() != null) {
                account.getBoardIds().remove(boardId);
            }
            accountDao.update(account);

            // Also update email table
            AccountByEmail abe = accountByEmailDao.findByEmail(account.getEmail());
            if (abe != null) {
                if (abe.getBoardIds() != null) {
                    abe.getBoardIds().remove(boardId);
                }
                accountByEmailDao.update(abe);
            }
        }
    }

    @Override
    public void close() {
        // Session is managed externally by CassandraConnectionManager
        logger.info("CassandraAccountRepository closed");
    }
}
