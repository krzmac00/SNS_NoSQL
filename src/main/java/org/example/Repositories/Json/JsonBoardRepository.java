package org.example.Repositories.Json;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.JsonSerializer;
import org.example.Cache.RedisJsonOperations;
import org.example.Entities.Board;
import org.example.Repositories.Interfaces.IBoardJsonRepository;
import org.example.Repositories.Interfaces.IBoardRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

public class JsonBoardRepository implements IBoardJsonRepository {
    private static final Logger logger = LoggerFactory.getLogger(JsonBoardRepository.class);

    private final IBoardRepository boardRepository;
    private final RedisJsonOperations redis;

    public JsonBoardRepository(IBoardRepository boardRepository, RedisJsonOperations redis) {
        this.boardRepository = boardRepository;
        this.redis = redis;
    }

    @Override
    public Optional<String> getByIdAsJson(ObjectId id) {
        String key = CacheKeyBuilder.boardById(id);

        Optional<String> cached = redis.jsonGetRaw(key);
        if (cached.isPresent()) {
            logger.debug("Raw JSON cache HIT for board {}", id);
            return cached;
        }

        logger.debug("Raw JSON cache MISS for board {}", id);
        Board board = boardRepository.getById(id);
        if (board == null) {
            return Optional.empty();
        }

        redis.jsonSet(key, board);
        return redis.jsonGetRaw(key);
    }

    @Override
    public String getAllAsJson() {
        List<Board> boards = boardRepository.getAll();

        for (Board board : boards) {
            String key = CacheKeyBuilder.boardById(board.getId());
            redis.jsonSet(key, board);
        }

        try {
            return JsonSerializer.serialize(boards);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize boards list: {}", e.getMessage());
            return "[]";
        }
    }

    @Override
    public String getBoardsByMemberAsJson(ObjectId accountId) {
        List<Board> boards = boardRepository.getBoardsByMember(accountId);

        for (Board board : boards) {
            String key = CacheKeyBuilder.boardById(board.getId());
            redis.jsonSet(key, board);
        }

        try {
            return JsonSerializer.serialize(boards);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize boards by member: {}", e.getMessage());
            return "[]";
        }
    }

    @Override
    public String getBoardsByOwnerAsJson(ObjectId ownerId) {
        List<Board> boards = boardRepository.getBoardsByOwner(ownerId);

        for (Board board : boards) {
            String key = CacheKeyBuilder.boardById(board.getId());
            redis.jsonSet(key, board);
        }

        try {
            return JsonSerializer.serialize(boards);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize boards by owner: {}", e.getMessage());
            return "[]";
        }
    }

    @Override
    public Optional<String> getPostsAsJson(ObjectId boardId) {
        String key = CacheKeyBuilder.boardById(boardId);

        Optional<String> cached = redis.jsonGetRaw(key, "$.posts");
        if (cached.isPresent()) {
            logger.debug("Raw JSON cache HIT for board posts {}", boardId);
            return cached;
        }

        Board board = boardRepository.getById(boardId);
        if (board == null) {
            return Optional.empty();
        }

        redis.jsonSet(key, board);
        return redis.jsonGetRaw(key, "$.posts");
    }

    @Override
    public Optional<String> getMembersAsJson(ObjectId boardId) {
        String key = CacheKeyBuilder.boardById(boardId);

        Optional<String> cached = redis.jsonGetRaw(key, "$.members");
        if (cached.isPresent()) {
            logger.debug("Raw JSON cache HIT for board members {}", boardId);
            return cached;
        }

        Board board = boardRepository.getById(boardId);
        if (board == null) {
            return Optional.empty();
        }

        redis.jsonSet(key, board);
        return redis.jsonGetRaw(key, "$.members");
    }
}
