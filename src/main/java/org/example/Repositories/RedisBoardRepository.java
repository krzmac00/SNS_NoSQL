package org.example.Repositories;

import org.bson.types.ObjectId;
import org.example.Entities.Board;
import org.example.Entities.BoardMember;
import org.example.Entities.Post;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class RedisBoardRepository extends AbstractRedisRepository {
    private static final Logger logger = LoggerFactory.getLogger(RedisBoardRepository.class);
    private static final String CACHE_PREFIX = "board:";

    private final MongoBoardRepository mongoRepository;

    public RedisBoardRepository(MongoBoardRepository mongoRepository) {
        super();
        this.mongoRepository = mongoRepository;
    }

    public RedisBoardRepository(MongoBoardRepository mongoRepository, String propertiesFile) {
        super(propertiesFile);
        this.mongoRepository = mongoRepository;
    }

    public void create(Board board) {
        mongoRepository.create(board);
        cacheBoard(board);
    }

    public Board getById(ObjectId id) {
        if (id == null) {
            return null;
        }

        String cacheKey = CACHE_PREFIX + id.toHexString();
        Board cached = getFromCache(cacheKey, Board.class);
        if (cached != null) {
            return cached;
        }

        Board board = mongoRepository.getById(id);
        if (board != null) {
            cacheBoard(board);
        }
        return board;
    }

    public List<Board> getAll() {
        return mongoRepository.getAll();
    }

    public boolean update(Board board) {
        boolean success = mongoRepository.update(board);
        if (success) {
            invalidateBoard(board.getId());
            cacheBoard(board);
        }
        return success;
    }

    public boolean delete(ObjectId id) {
        boolean success = mongoRepository.delete(id);
        if (success) {
            invalidateBoard(id);
        }
        return success;
    }

    public boolean addMember(ObjectId boardId, BoardMember member) {
        boolean success = mongoRepository.addMember(boardId, member);
        if (success) {
            invalidateBoard(boardId);
        }
        return success;
    }

    public boolean removeMember(ObjectId boardId, ObjectId accountId) {
        boolean success = mongoRepository.removeMember(boardId, accountId);
        if (success) {
            invalidateBoard(boardId);
        }
        return success;
    }

    public boolean addPost(ObjectId boardId, Post post) {
        boolean success = mongoRepository.addPost(boardId, post);
        if (success) {
            invalidateBoard(boardId);
        }
        return success;
    }

    public boolean removePost(ObjectId boardId, ObjectId postId) {
        boolean success = mongoRepository.removePost(boardId, postId);
        if (success) {
            invalidateBoard(boardId);
        }
        return success;
    }

    public List<Board> getBoardsByMember(ObjectId accountId) {
        return mongoRepository.getBoardsByMember(accountId);
    }

    public List<Board> getBoardsByOwner(ObjectId ownerId) {
        return mongoRepository.getBoardsByOwner(ownerId);
    }

    private void cacheBoard(Board board) {
        if (board == null || board.getId() == null) {
            return;
        }
        String cacheKey = CACHE_PREFIX + board.getId().toHexString();
        saveToCache(cacheKey, board, boardTtl);
    }

    private void invalidateBoard(ObjectId boardId) {
        if (boardId == null) {
            return;
        }
        deleteFromCache(CACHE_PREFIX + boardId.toHexString());
    }

    public void createInCache(Board board) {
        cacheBoard(board);
    }

    public void deleteFromCacheById(ObjectId id) {
        invalidateBoard(id);
    }

    public MongoBoardRepository getMongoRepository() {
        return mongoRepository;
    }

    public String getByIdAsJson(ObjectId id) {
        if (id == null) {
            return null;
        }
        return getJsonFromCache(CACHE_PREFIX + id.toHexString());
    }
}
