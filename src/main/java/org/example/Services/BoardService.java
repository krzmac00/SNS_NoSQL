package org.example.Services;

import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoClient;
import org.bson.types.ObjectId;
import org.example.Entities.*;
import org.example.Kafka.KafkaProducerService;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.example.Repositories.MongoPostRepository;
import org.example.Services.Interfaces.IBoardService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class BoardService implements IBoardService {
    private static final Logger logger = LoggerFactory.getLogger(BoardService.class);
    private final MongoBoardRepository boardRepository;
    private final MongoAccountRepository accountRepository;
    private final MongoPostRepository postRepository;
    private final MongoClient mongoClient;
    private final KafkaProducerService kafkaProducerService;

    public BoardService(MongoBoardRepository boardRepository, MongoAccountRepository accountRepository,
                        MongoPostRepository postRepository, MongoClient mongoClient,
                        KafkaProducerService kafkaProducerService) {
        this.boardRepository = boardRepository;
        this.accountRepository = accountRepository;
        this.postRepository = postRepository;
        this.mongoClient = mongoClient;
        this.kafkaProducerService = kafkaProducerService;
    }

    @Override
    public Optional<Board> createBoard(String name, ObjectId ownerId) {
        try (ClientSession session = mongoClient.startSession()) {
            return session.withTransaction(() -> {
                Account owner = accountRepository.getById(ownerId);
                if (owner == null) {
                    logger.warn("Owner account with id {} not found", ownerId);
                    return Optional.<Board>empty();
                }

                AccountSnapshot ownerSnapshot = AccountSnapshot.fromAccount(owner);
                Board board = new Board(name, ownerSnapshot);
                board.setCreatedAt(Instant.now());
                BoardMember ownerMember = BoardMember.fromAccount(owner, Instant.now());
                board.addMember(ownerMember);
                boardRepository.create(board);

                accountRepository.addBoardIdToAccount(ownerId, board.getId());

                logger.info("Created board with id: {} and owner: {}", board.getId(), ownerId);

                // Send to Kafka after successful MongoDB transaction
                try {
                    kafkaProducerService.sendBoardCreated(board);
                } catch (Exception e) {
                    logger.error("Failed to send Kafka message for board {}: {}",
                            board.getId(), e.getMessage());
                    // Note: MongoDB transaction already committed
                }

                return Optional.of(board);
            });
        } catch (Exception e) {
            logger.error("Error creating board: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public boolean deleteBoard(ObjectId boardId, ObjectId accountId) {
        try (ClientSession session = mongoClient.startSession()) {
            return session.withTransaction(() -> {
                Board board = boardRepository.getById(boardId);
                Account account = accountRepository.getById(accountId);

                if (board == null || account == null) {
                    logger.warn("Board or account not found");
                    return false;
                }

                boolean isMember = board.getMembers().stream()
                        .anyMatch(m -> m.getAccount().getId().equals(accountId));
                if (!(account instanceof Admin) && !isMember) {
                    logger.warn("Account {} is not authorized to delete board {}", accountId, boardId);
                    return false;
                }

                // Remove board from all members' boards
                for (BoardMember member : board.getMembers()) {
                    accountRepository.removeBoardIdFromAccount(member.getAccount().getId(), boardId);
                }

                // Delete all posts in the board
                postRepository.deleteByBoard(board);

                // Delete the board
                boolean deleted = boardRepository.delete(boardId);
                if (deleted) {
                    logger.info("Deleted board with id: {}", boardId);
                }
                return deleted;
            });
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
    public Optional<Board> getBoardById(ObjectId boardId) {
        return Optional.ofNullable(boardRepository.getById(boardId));
    }

    @Override
    public List<Board> getAllBoards() {
        return boardRepository.getAll();
    }

    @Override
    public boolean addUserToBoard(ObjectId boardId, ObjectId accountId) {
        try (ClientSession session = mongoClient.startSession()) {
            return session.withTransaction(() -> {
                Board board = boardRepository.getById(boardId);
                Account account = accountRepository.getById(accountId);

                if (board == null || account == null) {
                    logger.warn("Board or account not found");
                    return false;
                }

                boolean isMember = board.getMembers().stream()
                        .anyMatch(m -> m.getAccount().getId().equals(accountId));
                if (isMember) {
                    logger.warn("Account {} is already a member of board {}", accountId, boardId);
                    return false;
                }

                // Add to both sides
                BoardMember member = BoardMember.fromAccount(account, Instant.now());
                boardRepository.addMember(boardId, member);
                accountRepository.addBoardIdToAccount(accountId, boardId);

                logger.info("Added account {} to board {}", accountId, boardId);
                return true;
            });
        } catch (Exception e) {
            logger.error("Error adding user to board: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean removeUserFromBoard(ObjectId boardId, ObjectId accountId) {
        try (ClientSession session = mongoClient.startSession()) {
            return session.withTransaction(() -> {
                Board board = boardRepository.getById(boardId);
                Account account = accountRepository.getById(accountId);

                if (board == null || account == null) {
                    logger.warn("Board or account not found");
                    return false;
                }

                boolean isMember = board.getMembers().stream()
                        .anyMatch(m -> m.getAccount().getId().equals(accountId));
                if (!isMember) {
                    logger.warn("Account {} is not a member of board {}", accountId, boardId);
                    return false;
                }

                // Remove from both sides
                boardRepository.removeMember(boardId, accountId);
                accountRepository.removeBoardIdFromAccount(accountId, boardId);

                logger.info("Removed account {} from board {}", accountId, boardId);
                return true;
            });
        } catch (Exception e) {
            logger.error("Error removing user from board: {}", e.getMessage());
            return false;
        }
    }
}
