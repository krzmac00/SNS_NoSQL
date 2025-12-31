package org.example.Services;

import org.example.Entities.Account;
import org.example.Entities.Board;
import org.example.Entities.BoardMember;
import org.example.Repositories.CassandraAccountRepository;
import org.example.Repositories.CassandraBoardRepository;
import org.example.Repositories.CassandraPostRepository;
import org.example.Services.Interfaces.IBoardService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class BoardService implements IBoardService {
    private static final Logger logger = LoggerFactory.getLogger(BoardService.class);
    private final CassandraBoardRepository boardRepository;
    private final CassandraAccountRepository accountRepository;
    private final CassandraPostRepository postRepository;

    public BoardService(CassandraBoardRepository boardRepository, CassandraAccountRepository accountRepository,
                        CassandraPostRepository postRepository) {
        this.boardRepository = boardRepository;
        this.accountRepository = accountRepository;
        this.postRepository = postRepository;
    }

    @Override
    public Optional<Board> createBoard(String name, UUID ownerId) {
        try {
            Account owner = accountRepository.getById(ownerId);
            if (owner == null) {
                logger.warn("Owner account with id {} not found", ownerId);
                return Optional.empty();
            }

            Board board = new Board(name, owner);
            board.setCreatedAt(Instant.now());
            boardRepository.create(board);

            // Add owner as first member
            BoardMember ownerMember = BoardMember.fromAccount(board.getId(), owner, Instant.now());
            boardRepository.addMember(board.getId(), ownerMember);

            // Add board ID to owner's account
            accountRepository.addBoardIdToAccount(ownerId, board.getId());

            logger.info("Created board with id: {} and owner: {}", board.getId(), ownerId);
            return Optional.of(board);
        } catch (Exception e) {
            logger.error("Error creating board: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public boolean deleteBoard(UUID boardId, UUID accountId) {
        try {
            Board board = boardRepository.getById(boardId);
            Account account = accountRepository.getById(accountId);

            if (board == null || account == null) {
                logger.warn("Board or account not found");
                return false;
            }

            // Check authorization: must be admin or member
            boolean isMember = boardRepository.isMember(boardId, accountId);
            if (!account.isAdmin() && !isMember) {
                logger.warn("Account {} is not authorized to delete board {}", accountId, boardId);
                return false;
            }

            // Remove board from all members' accounts
            List<BoardMember> members = boardRepository.getMembers(boardId);
            for (BoardMember member : members) {
                accountRepository.removeBoardIdFromAccount(member.getAccountId(), boardId);
            }

            // Delete all posts in the board
            postRepository.deleteByBoardId(boardId);

            // Delete the board (also deletes board_members)
            boolean deleted = boardRepository.delete(boardId);
            if (deleted) {
                logger.info("Deleted board with id: {}", boardId);
            }
            return deleted;
        } catch (Exception e) {
            logger.error("Error deleting board: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean updateBoard(Board board) {
        try {
            Board existingBoard = boardRepository.getById(board.getId());
            if (existingBoard == null) {
                logger.warn("Board with id {} not found", board.getId());
                return false;
            }

            return boardRepository.update(board);
        } catch (Exception e) {
            logger.error("Error updating board: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public Optional<Board> getBoardById(UUID boardId) {
        return Optional.ofNullable(boardRepository.getById(boardId));
    }

    @Override
    public List<Board> getAllBoards() {
        return boardRepository.getAll();
    }

    @Override
    public boolean addUserToBoard(UUID boardId, UUID accountId) {
        try {
            Board board = boardRepository.getById(boardId);
            Account account = accountRepository.getById(accountId);

            if (board == null || account == null) {
                logger.warn("Board or account not found");
                return false;
            }

            // Check if already a member
            if (boardRepository.isMember(boardId, accountId)) {
                logger.warn("Account {} is already a member of board {}", accountId, boardId);
                return false;
            }

            // Add to both sides
            BoardMember member = BoardMember.fromAccount(boardId, account, Instant.now());
            boardRepository.addMember(boardId, member);
            accountRepository.addBoardIdToAccount(accountId, boardId);

            logger.info("Added account {} to board {}", accountId, boardId);
            return true;
        } catch (Exception e) {
            logger.error("Error adding user to board: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean removeUserFromBoard(UUID boardId, UUID accountId) {
        try {
            Board board = boardRepository.getById(boardId);
            Account account = accountRepository.getById(accountId);

            if (board == null || account == null) {
                logger.warn("Board or account not found");
                return false;
            }

            // Check if member
            if (!boardRepository.isMember(boardId, accountId)) {
                logger.warn("Account {} is not a member of board {}", accountId, boardId);
                return false;
            }

            // Remove from both sides
            boardRepository.removeMember(boardId, accountId);
            accountRepository.removeBoardIdFromAccount(accountId, boardId);

            logger.info("Removed account {} from board {}", accountId, boardId);
            return true;
        } catch (Exception e) {
            logger.error("Error removing user from board: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public List<BoardMember> getBoardMembers(UUID boardId) {
        return boardRepository.getMembers(boardId);
    }
}
