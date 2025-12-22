package org.example.Repositories.Interfaces;

import org.bson.types.ObjectId;
import org.example.Entities.Account;

import java.util.List;

public interface IAccountRepository {
    void create(Account account);
    Account getById(ObjectId id);
    List<Account> getAll();
    boolean update(Account account);
    boolean delete(ObjectId id);

    Account getByEmail(String email);
    Account getByUsername(String username);

    boolean addBoardIdToAccount(ObjectId accountId, ObjectId boardId);
    boolean removeBoardIdFromAccount(ObjectId accountId, ObjectId boardId);
    boolean addPostIdToAccount(ObjectId accountId, ObjectId postId);
    boolean removePostIdFromAccount(ObjectId accountId, ObjectId postId);
    boolean addCommentIdToAccount(ObjectId accountId, ObjectId commentId);
    boolean removeCommentIdFromAccount(ObjectId accountId, ObjectId commentId);
}
