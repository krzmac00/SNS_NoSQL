package org.example.Dao;

import com.datastax.oss.driver.api.core.PagingIterable;
import com.datastax.oss.driver.api.mapper.annotations.*;
import org.example.Entities.BoardMember;

import java.util.UUID;

@Dao
public interface BoardMemberDao {

    @Select
    BoardMember findByBoardIdAndAccountId(UUID boardId, UUID accountId);

    @Insert
    void save(BoardMember member);

    @Delete
    void delete(BoardMember member);

    @Query("SELECT * FROM board_members WHERE board_id = ?0")
    PagingIterable<BoardMember> findByBoardId(UUID boardId);

    @Query("DELETE FROM board_members WHERE board_id = ?0 AND account_id = ?1")
    void deleteByBoardIdAndAccountId(UUID boardId, UUID accountId);

    @Query("DELETE FROM board_members WHERE board_id = ?0")
    void deleteByBoardId(UUID boardId);
}
