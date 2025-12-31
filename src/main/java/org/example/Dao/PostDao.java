package org.example.Dao;

import com.datastax.oss.driver.api.core.PagingIterable;
import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.Post;

import java.util.UUID;

@Dao
public interface PostDao {

    @Select
    Post findById(UUID id);

    @Insert
    void save(Post post);

    @Update
    void update(Post post);

    @Delete
    void delete(Post post);

    @Query("SELECT * FROM posts")
    PagingIterable<Post> findAll();
}
