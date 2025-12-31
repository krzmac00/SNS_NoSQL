package org.example.Services.Interfaces;

import org.example.Entities.Account;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IAccountService {
    Optional<Account> createAccount(String email, String password, boolean isAdmin);
    boolean deleteAccount(UUID accountId);
    boolean updateAccount(Account account);
    Optional<Account> getAccountById(UUID accountId);
    Optional<Account> getAccountByEmail(String email);
    List<Account> getAllAccounts();
}
