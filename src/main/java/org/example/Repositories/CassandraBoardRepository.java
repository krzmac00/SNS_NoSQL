package org.example.Repositories;

import com.datastax.oss.driver.api.core.CqlSession;
import org.example.Dao.BoardDao;
import org.example.Dao.BoardMemberDao;
import org.example.Entities.Board;
import org.example.Entities.BoardMember;
import org.example.Mappers.SnsMapper;
import org.example.Repositories.Interfaces.IBoardRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CassandraBoardRepository implements IBoardRepository {
    private static final Logger logger = LoggerFactory.getLogger(CassandraBoardRepository.class);
    private final CqlSession session;
    private final BoardDao boardDao;
    private final BoardMemberDao boardMemberDao;

    public CassandraBoardRepository(CqlSession session) {
        this.session = session;
        SnsMapper mapper = SnsMapper.builder(session).build();
        this.boardDao = mapper.boardDao();
        this.boardMemberDao = mapper.boardMemberDao();
    }

    @Override
    public void create(Board board) {
        if (board.getId() == null) {
            board.setId(UUID.randomUUID());
        }
        boardDao.save(board);
        logger.info("Created board with id: {}", board.getId());
    }

    @Override
    public Board getById(UUID id) {
        return boardDao.findById(id);
    }

    @Override
    public List<Board> getAll() {
        List<Board> boards = new ArrayList<>();
        boardDao.findAll().forEach(boards::add);
        return boards;
    }

    @Override
    public boolean update(Board board) {
        try {
            Board existing = boardDao.findById(board.getId());
            if (existing == null) {
                return false;
            }
            board.setVersion(existing.getVersion() + 1);
            boardDao.update(board);
            return true;
        } catch (Exception e) {
            logger.error("Error updating board: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean delete(UUID id) {
        try {
            Board board = boardDao.findById(id);
            if (board == null) {
                return false;
            }
            // Delete all board members first
            boardMemberDao.deleteByBoardId(id);
            // Then delete the board
            boardDao.delete(board);
            logger.info("Deleted board with id: {}", id);
            return true;
        } catch (Exception e) {
            logger.error("Error deleting board: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public void addMember(UUID boardId, BoardMember member) {
        member.setBoardId(boardId);
        boardMemberDao.save(member);
        logger.info("Added member {} to board {}", member.getAccountId(), boardId);
    }

    @Override
    public void removeMember(UUID boardId, UUID accountId) {
        boardMemberDao.deleteByBoardIdAndAccountId(boardId, accountId);
        logger.info("Removed member {} from board {}", accountId, boardId);
    }

    @Override
    public List<BoardMember> getMembers(UUID boardId) {
        List<BoardMember> members = new ArrayList<>();
        boardMemberDao.findByBoardId(boardId).forEach(members::add);
        return members;
    }

    @Override
    public boolean isMember(UUID boardId, UUID accountId) {
        return boardMemberDao.findByBoardIdAndAccountId(boardId, accountId) != null;
    }

    @Override
    public void close() {
        logger.info("CassandraBoardRepository closed");
    }
}
