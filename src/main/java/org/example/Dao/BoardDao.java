package org.example.Dao;

import com.datastax.oss.driver.api.core.PagingIterable;
import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.Board;

import java.util.UUID;

@Dao
public interface BoardDao {

    @Select
    Board findById(UUID id);

    @Insert
    void save(Board board);

    @Update
    void update(Board board);

    @Delete
    void delete(Board board);

    @Query("SELECT * FROM boards")
    PagingIterable<Board> findAll();
}
