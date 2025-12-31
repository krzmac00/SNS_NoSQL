package org.example.Repositories.Interfaces;

import org.example.Entities.Account;

import java.util.List;
import java.util.UUID;

public interface IAccountRepository extends AutoCloseable {
    void create(Account account);
    Account getById(UUID id);
    Account getByEmail(String email);
    List<Account> getAll();
    boolean update(Account account);
    boolean delete(UUID id);
    void addBoardIdToAccount(UUID accountId, UUID boardId);
    void removeBoardIdFromAccount(UUID accountId, UUID boardId);

    @Override
    void close();
}
