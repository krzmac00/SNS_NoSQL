package org.example.Repositories.Cached;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.JsonSerializer;
import org.example.Cache.RedisJsonOperations;
import org.example.Entities.Board;
import org.example.Entities.BoardMember;
import org.example.Entities.Post;
import org.example.Repositories.Interfaces.IBoardJsonRepository;
import org.example.Repositories.Interfaces.IBoardRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

public class CachedBoardRepository implements IBoardRepository, IBoardJsonRepository {
    private static final Logger logger = LoggerFactory.getLogger(CachedBoardRepository.class);

    private final IBoardRepository delegate;
    private final RedisJsonOperations redis;
    private final long ttlSeconds;

    public CachedBoardRepository(IBoardRepository delegate, RedisJsonOperations redis) {
        this(delegate, redis, 3600);
    }

    public CachedBoardRepository(IBoardRepository delegate, RedisJsonOperations redis, long ttlSeconds) {
        this.delegate = delegate;
        this.redis = redis;
        this.ttlSeconds = ttlSeconds;
    }

    @Override
    public void create(Board board) {
        delegate.create(board);

        if (board.getId() != null) {
            cacheBoard(board);
            invalidateListCaches(board);
        }
    }

    @Override
    public Board getById(ObjectId id) {
        String key = CacheKeyBuilder.boardById(id);

        Optional<Board> cached = redis.jsonGet(key, Board.class);
        if (cached.isPresent()) {
            logger.debug("Cache HIT for board {}", id);
            return cached.get();
        }

        logger.debug("Cache MISS for board {}", id);
        Board board = delegate.getById(id);

        if (board != null) {
            cacheBoard(board);
        }

        return board;
    }

    @Override
    public List<Board> getAll() {
        List<Board> boards = delegate.getAll();

        for (Board board : boards) {
            cacheBoard(board);
        }

        return boards;
    }

    @Override
    public boolean update(Board board) {
        boolean success = delegate.update(board);

        if (success) {
            cacheBoard(board);
        }

        return success;
    }

    @Override
    public boolean delete(ObjectId id) {
        Board board = getById(id);

        boolean success = delegate.delete(id);

        if (success && board != null) {
            invalidateBoard(board);
        }

        return success;
    }

    @Override
    public boolean addMember(ObjectId boardId, BoardMember member) {
        boolean success = delegate.addMember(boardId, member);

        if (success) {
            // Invalidate cache - next read will refresh with updated data
            refreshCache(boardId);
            redis.jsonDel(CacheKeyBuilder.boardsByMember(member.getAccount().getId()));
        }

        return success;
    }

    @Override
    public boolean removeMember(ObjectId boardId, ObjectId accountId) {
        boolean success = delegate.removeMember(boardId, accountId);

        if (success) {
            refreshCache(boardId);
            redis.jsonDel(CacheKeyBuilder.boardsByMember(accountId));
        }

        return success;
    }

    @Override
    public boolean addPost(ObjectId boardId, Post post) {
        boolean success = delegate.addPost(boardId, post);

        if (success) {
            // Invalidate cache - next read will refresh with updated data
            refreshCache(boardId);
        }

        return success;
    }

    @Override
    public boolean removePost(ObjectId boardId, ObjectId postId) {
        boolean success = delegate.removePost(boardId, postId);

        if (success) {
            refreshCache(boardId);
        }

        return success;
    }

    @Override
    public List<Board> getBoardsByMember(ObjectId accountId) {
        List<Board> boards = delegate.getBoardsByMember(accountId);

        for (Board board : boards) {
            cacheBoard(board);
        }

        return boards;
    }

    @Override
    public List<Board> getBoardsByOwner(ObjectId ownerId) {
        List<Board> boards = delegate.getBoardsByOwner(ownerId);

        for (Board board : boards) {
            cacheBoard(board);
        }

        return boards;
    }

    private void cacheBoard(Board board) {
        if (!redis.isAvailable()) return;

        String key = CacheKeyBuilder.boardById(board.getId());
        redis.jsonSet(key, board, ttlSeconds);
    }

    private void invalidateBoard(Board board) {
        redis.jsonDel(CacheKeyBuilder.boardById(board.getId()));
        redis.jsonDel(CacheKeyBuilder.boardsByOwner(board.getOwner().getId()));

        for (BoardMember member : board.getMembers()) {
            redis.jsonDel(CacheKeyBuilder.boardsByMember(member.getAccount().getId()));
        }
    }

    private void invalidateListCaches(Board board) {
        redis.jsonDel(CacheKeyBuilder.allBoards());
        redis.jsonDel(CacheKeyBuilder.boardsByOwner(board.getOwner().getId()));
    }

    private void refreshCache(ObjectId boardId) {
        redis.jsonDel(CacheKeyBuilder.boardById(boardId));
    }

    // IBoardJsonRepository implementation

    @Override
    public Optional<String> getByIdAsJson(ObjectId id) {
        String key = CacheKeyBuilder.boardById(id);

        Optional<String> cached = redis.jsonGetRaw(key);
        if (cached.isPresent()) {
            logger.debug("Raw JSON cache HIT for board {}", id);
            return cached;
        }

        logger.debug("Raw JSON cache MISS for board {}", id);
        Board board = delegate.getById(id);
        if (board == null) {
            return Optional.empty();
        }

        // Serialize once, cache and return directly (no double-read)
        try {
            String json = JsonSerializer.serialize(board);
            redis.jsonSet(key, board, ttlSeconds);
            return Optional.of(json);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize board {}: {}", id, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public String getAllAsJson() {
        List<Board> boards = delegate.getAll();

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
        List<Board> boards = delegate.getBoardsByMember(accountId);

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
        List<Board> boards = delegate.getBoardsByOwner(ownerId);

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
        // Get full board and serialize posts array
        Board board = getById(boardId);
        if (board == null) {
            return Optional.empty();
        }

        try {
            return Optional.of(JsonSerializer.serialize(board.getPosts()));
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize board posts {}: {}", boardId, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public Optional<String> getMembersAsJson(ObjectId boardId) {
        // Get full board and serialize members array
        Board board = getById(boardId);
        if (board == null) {
            return Optional.empty();
        }

        try {
            return Optional.of(JsonSerializer.serialize(board.getMembers()));
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize board members {}: {}", boardId, e.getMessage());
            return Optional.empty();
        }
    }
}
