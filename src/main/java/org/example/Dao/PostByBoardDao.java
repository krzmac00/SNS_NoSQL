package org.example.Dao;

import com.datastax.oss.driver.api.core.PagingIterable;
import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.PostByBoard;

import java.time.Instant;
import java.util.UUID;

@Dao
public interface PostByBoardDao {

    @Select
    PostByBoard findByBoardIdAndCreatedAtAndId(UUID boardId, Instant createdAt, UUID id);

    @Insert
    void save(PostByBoard post);

    @Delete
    void delete(PostByBoard post);

    @Query("SELECT * FROM posts_by_board WHERE board_id = :boardId")
    PagingIterable<PostByBoard> findByBoardId(UUID boardId);

    @Query("DELETE FROM posts_by_board WHERE board_id = :boardId AND created_at = :createdAt AND id = :id")
    void deleteByBoardIdAndCreatedAtAndId(UUID boardId, Instant createdAt, UUID id);

    @Query("DELETE FROM posts_by_board WHERE board_id = :boardId")
    void deleteByBoardId(UUID boardId);
}
