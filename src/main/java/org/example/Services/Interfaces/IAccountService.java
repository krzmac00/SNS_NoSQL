package org.example.Services.Interfaces;

import org.bson.types.ObjectId;
import org.example.Entities.Account;

import java.util.List;
import java.util.Optional;

public interface IAccountService {
    Optional<Account> createAccount(String email, String password, boolean isAdmin);
    boolean deleteAccount(ObjectId accountId);
    boolean updateAccount(Account account);
    Optional<Account> getAccountById(ObjectId accountId);
    Optional<Account> getAccountByEmail(String email);
    List<Account> getAllAccounts();
}
