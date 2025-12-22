package org.example.Repositories.Cached;

import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.RedisJsonOperations;
import org.example.Entities.Board;
import org.example.Entities.BoardMember;
import org.example.Entities.Post;
import org.example.Repositories.Interfaces.IBoardRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

public class CachedBoardRepository implements IBoardRepository {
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
            String key = CacheKeyBuilder.boardById(boardId);
            if (redis.exists(key)) {
                redis.jsonArrAppend(key, "$.members", member);
            }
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
            String key = CacheKeyBuilder.boardById(boardId);
            if (redis.exists(key)) {
                redis.jsonArrAppend(key, "$.posts", post);
            }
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
}
