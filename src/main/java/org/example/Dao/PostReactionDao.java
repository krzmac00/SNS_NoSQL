package org.example.Dao;

import com.datastax.oss.driver.api.core.PagingIterable;
import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.PostReaction;

import java.util.UUID;

@Dao
public interface PostReactionDao {

    @Select
    PostReaction findByPostIdAndAccountId(UUID postId, UUID accountId);

    @Insert
    void save(PostReaction reaction);

    @Delete
    void delete(PostReaction reaction);

    @Query("SELECT * FROM post_reactions WHERE post_id = :postId")
    PagingIterable<PostReaction> findByPostId(UUID postId);

    @Query("DELETE FROM post_reactions WHERE post_id = :postId")
    void deleteByPostId(UUID postId);
}
