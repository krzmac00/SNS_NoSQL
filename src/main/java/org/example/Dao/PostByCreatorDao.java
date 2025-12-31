package org.example.Dao;

import com.datastax.oss.driver.api.core.PagingIterable;
import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.PostByCreator;

import java.time.Instant;
import java.util.UUID;

@Dao
public interface PostByCreatorDao {

    @Insert
    void save(PostByCreator post);

    @Delete
    void delete(PostByCreator post);

    @Query("SELECT * FROM posts_by_creator WHERE creator_id = :creatorId")
    PagingIterable<PostByCreator> findByCreatorId(UUID creatorId);

    @Query("DELETE FROM posts_by_creator WHERE creator_id = :creatorId AND created_at = :createdAt AND id = :id")
    void deleteByCreatorIdAndCreatedAtAndId(UUID creatorId, Instant createdAt, UUID id);
}
