package org.example.Dao;

import com.datastax.oss.driver.api.core.PagingIterable;
import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.CommentReaction;

import java.util.UUID;

@Dao
public interface CommentReactionDao {

    @Select
    CommentReaction findByPostIdAndCommentIdAndAccountId(UUID postId, UUID commentId, UUID accountId);

    @Insert
    void save(CommentReaction reaction);

    @Delete
    void delete(CommentReaction reaction);

    @Query("SELECT * FROM comment_reactions WHERE post_id = ?0 AND comment_id = ?1")
    PagingIterable<CommentReaction> findByPostIdAndCommentId(UUID postId, UUID commentId);

    @Query("DELETE FROM comment_reactions WHERE post_id = ?0 AND comment_id = ?1")
    void deleteByPostIdAndCommentId(UUID postId, UUID commentId);
}
