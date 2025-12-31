package org.example.Dao;

import com.datastax.oss.driver.api.core.PagingIterable;
import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.Comment;

import java.time.Instant;
import java.util.UUID;

@Dao
public interface CommentDao {

    @Select
    Comment findByPostIdAndCreatedAtAndId(UUID postId, Instant createdAt, UUID id);

    @Insert
    void save(Comment comment);

    @Update
    void update(Comment comment);

    @Delete
    void delete(Comment comment);

    @Query("SELECT * FROM comments WHERE post_id = ?0")
    PagingIterable<Comment> findByPostId(UUID postId);

    @Query("DELETE FROM comments WHERE post_id = ?0 AND created_at = ?1 AND id = ?2")
    void deleteByPostIdAndCreatedAtAndId(UUID postId, Instant createdAt, UUID id);

    @Query("DELETE FROM comments WHERE post_id = ?0")
    void deleteByPostId(UUID postId);
}
