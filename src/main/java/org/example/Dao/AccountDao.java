package org.example.Dao;

import com.datastax.oss.driver.api.core.PagingIterable;
import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.Account;

import java.util.UUID;

@Dao
public interface AccountDao {

    @Select
    Account findById(UUID id);

    @Insert
    void save(Account account);

    @Update
    void update(Account account);

    @Delete
    void delete(Account account);

    @Query("SELECT * FROM accounts")
    PagingIterable<Account> findAll();

    @Query("UPDATE accounts SET board_ids = board_ids + {?1} WHERE id = ?0")
    void addBoardId(UUID accountId, UUID boardId);

    @Query("UPDATE accounts SET board_ids = board_ids - {?1} WHERE id = ?0")
    void removeBoardId(UUID accountId, UUID boardId);

    @Query("UPDATE accounts SET post_ids = post_ids + {?1} WHERE id = ?0")
    void addPostId(UUID accountId, UUID postId);

    @Query("UPDATE accounts SET post_ids = post_ids - {?1} WHERE id = ?0")
    void removePostId(UUID accountId, UUID postId);

    @Query("UPDATE accounts SET comment_ids = comment_ids + {?1} WHERE id = ?0")
    void addCommentId(UUID accountId, UUID commentId);

    @Query("UPDATE accounts SET comment_ids = comment_ids - {?1} WHERE id = ?0")
    void removeCommentId(UUID accountId, UUID commentId);
}
