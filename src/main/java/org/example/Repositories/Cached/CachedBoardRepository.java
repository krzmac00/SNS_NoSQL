package org.example.Repositories.Cached;

import com.fasterxml.jackson.core.type.TypeReference;
import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.RedisSerializer;
import org.example.Config.RedisConnectionManager;
import org.example.Entities.Board;
import org.example.Entities.BoardMember;
import org.example.Entities.Post;
import org.example.Repositories.MongoBoardRepository;
import org.example.Repositories.Interfaces.MongoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import redis.clients.jedis.Jedis;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

public class CachedBoardRepository implements MongoRepository<Board> {
    private static final Logger logger = LoggerFactory.getLogger(CachedBoardRepository.class);
    private final MongoBoardRepository mongoRepository;
    private final RedisConnectionManager redisManager;
    private final RedisSerializer serializer;
    private final int ttl;
    private final int queryTtl;

    public CachedBoardRepository(MongoBoardRepository mongoRepository, RedisConnectionManager redisManager) {
        this.mongoRepository = mongoRepository;
        this.redisManager = redisManager;
        this.serializer = new RedisSerializer();
        this.ttl = loadTtl("cache.ttl.board", 1800);
        this.queryTtl = loadTtl("cache.ttl.query", 600);
    }

    private int loadTtl(String propertyName, int defaultValue) {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("redis.properties")) {
            if (input != null) {
                properties.load(input);
                return Integer.parseInt(properties.getProperty(propertyName, String.valueOf(defaultValue)));
            }
        } catch (IOException | NumberFormatException e) {
            logger.warn("Could not load TTL from properties, using default: {}", e.getMessage());
        }
        return defaultValue;
    }

    @Override
    public void create(Board board) {
        mongoRepository.create(board);

        // Cache board (without posts)
        cacheBoard(board);

        // Invalidate query caches for owner
        invalidateQueryCaches(board);
    }

    @Override
    public Board getById(ObjectId id) {
        // Try cache first
        try (Jedis jedis = redisManager.getConnection()) {
            String key = CacheKeyBuilder.boardById(id);
            String cached = jedis.get(key);
            if (cached != null) {
                logger.debug("Cache hit for board ID: {}", id);
                return serializer.deserialize(cached, Board.class);
            }
        } catch (Exception e) {
            logger.warn("Redis error on getById, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss - query MongoDB
        logger.debug("Cache miss for board ID: {}", id);
        Board board = mongoRepository.getById(id);
        if (board != null) {
            cacheBoard(board);
        }
        return board;
    }

    @Override
    public List<Board> getAll() {
        // Don't cache getAll - too dynamic
        return mongoRepository.getAll();
    }

    @Override
    public boolean update(Board board) {
        // Get old board to identify affected members
        Board oldBoard = null;
        try {
            oldBoard = getById(board.getId());
        } catch (Exception e) {
            logger.warn("Could not get old board for update: {}", e.getMessage());
        }

        boolean success = mongoRepository.update(board);
        if (success) {
            // Invalidate board cache
            invalidateBoardCache(board.getId());

            // Invalidate query caches for all affected members
            if (oldBoard != null) {
                for (BoardMember member : oldBoard.getMembers()) {
                    invalidateMemberQueryCache(member.getAccount().getId());
                }
            }
            for (BoardMember member : board.getMembers()) {
                invalidateMemberQueryCache(member.getAccount().getId());
            }

            // Invalidate owner query cache
            if (board.getOwner() != null) {
                invalidateOwnerQueryCache(board.getOwner().getId());
            }
        }
        return success;
    }

    @Override
    public boolean delete(ObjectId id) {
        // Get board to identify members before deletion
        Board board = mongoRepository.getById(id);

        boolean success = mongoRepository.delete(id);
        if (success && board != null) {
            // Invalidate board cache
            invalidateBoardCache(id);

            // Invalidate all member query caches
            for (BoardMember member : board.getMembers()) {
                invalidateMemberQueryCache(member.getAccount().getId());
            }

            // Invalidate owner query cache
            if (board.getOwner() != null) {
                invalidateOwnerQueryCache(board.getOwner().getId());
            }

            // Invalidate posts by board cache
            invalidatePostsByBoardCache(id);
        }
        return success;
    }

    public boolean addMember(ObjectId boardId, BoardMember member) {
        boolean success = mongoRepository.addMember(boardId, member);
        if (success) {
            invalidateBoardCache(boardId);
            invalidateMemberQueryCache(member.getAccount().getId());
        }
        return success;
    }

    public boolean removeMember(ObjectId boardId, ObjectId accountId) {
        boolean success = mongoRepository.removeMember(boardId, accountId);
        if (success) {
            invalidateBoardCache(boardId);
            invalidateMemberQueryCache(accountId);
        }
        return success;
    }

    public boolean addPost(ObjectId boardId, Post post) {
        boolean success = mongoRepository.addPost(boardId, post);
        if (success) {
            // Invalidate board cache (structure changed)
            invalidateBoardCache(boardId);
            // Invalidate posts by board cache
            invalidatePostsByBoardCache(boardId);
        }
        return success;
    }

    public boolean removePost(ObjectId boardId, ObjectId postId) {
        boolean success = mongoRepository.removePost(boardId, postId);
        if (success) {
            invalidateBoardCache(boardId);
            invalidatePostsByBoardCache(boardId);
        }
        return success;
    }

    public List<Board> getBoardsByMember(ObjectId accountId) {
        // Try to get cached board IDs
        try (Jedis jedis = redisManager.getConnection()) {
            String key = CacheKeyBuilder.boardsByMember(accountId);
            String cached = jedis.get(key);
            if (cached != null) {
                logger.debug("Cache hit for boards by member: {}", accountId);
                List<String> boardIdStrings = serializer.deserialize(cached, new TypeReference<List<String>>() {});
                if (boardIdStrings != null) {
                    // Fetch each board from cache/DB
                    List<Board> boards = new ArrayList<>();
                    for (String idStr : boardIdStrings) {
                        Board board = getById(new ObjectId(idStr));
                        if (board != null) {
                            boards.add(board);
                        }
                    }
                    return boards;
                }
            }
        } catch (Exception e) {
            logger.warn("Redis error on getBoardsByMember, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss - query MongoDB
        logger.debug("Cache miss for boards by member: {}", accountId);
        List<Board> boards = mongoRepository.getBoardsByMember(accountId);

        // Cache board IDs
        cacheQueryResult(CacheKeyBuilder.boardsByMember(accountId), boards);

        // Cache each board individually
        for (Board board : boards) {
            cacheBoard(board);
        }

        return boards;
    }

    public List<Board> getBoardsByOwner(ObjectId ownerId) {
        // Try to get cached board IDs
        try (Jedis jedis = redisManager.getConnection()) {
            String key = CacheKeyBuilder.boardsByOwner(ownerId);
            String cached = jedis.get(key);
            if (cached != null) {
                logger.debug("Cache hit for boards by owner: {}", ownerId);
                List<String> boardIdStrings = serializer.deserialize(cached, new TypeReference<List<String>>() {});
                if (boardIdStrings != null) {
                    List<Board> boards = new ArrayList<>();
                    for (String idStr : boardIdStrings) {
                        Board board = getById(new ObjectId(idStr));
                        if (board != null) {
                            boards.add(board);
                        }
                    }
                    return boards;
                }
            }
        } catch (Exception e) {
            logger.warn("Redis error on getBoardsByOwner, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss - query MongoDB
        logger.debug("Cache miss for boards by owner: {}", ownerId);
        List<Board> boards = mongoRepository.getBoardsByOwner(ownerId);

        // Cache board IDs
        cacheQueryResult(CacheKeyBuilder.boardsByOwner(ownerId), boards);

        // Cache each board individually
        for (Board board : boards) {
            cacheBoard(board);
        }

        return boards;
    }

    private void cacheBoard(Board board) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            // Create a copy without posts for caching
            Board boardForCache = new Board();
            boardForCache.setId(board.getId());
            boardForCache.setName(board.getName());
            boardForCache.setOwner(board.getOwner());
            boardForCache.setCreatedAt(board.getCreatedAt());
            boardForCache.setVersion(board.getVersion());
            boardForCache.clearAndAddAllMembers(board.getMembers());
            // Don't include posts - leave empty

            String json = serializer.serialize(boardForCache);
            jedis.setex(CacheKeyBuilder.boardById(board.getId()), ttl, json);
            logger.debug("Cached board {} (without posts)", board.getId());
        } catch (Exception e) {
            logger.warn("Failed to cache board: {}", e.getMessage());
        }
    }

    private void cacheQueryResult(String key, List<Board> boards) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            List<String> boardIds = boards.stream()
                    .map(b -> b.getId().toHexString())
                    .collect(Collectors.toList());
            String json = serializer.serialize(boardIds);
            jedis.setex(key, queryTtl, json);
            logger.debug("Cached query result for key: {}", key);
        } catch (Exception e) {
            logger.warn("Failed to cache query result: {}", e.getMessage());
        }
    }

    private void invalidateBoardCache(ObjectId boardId) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del(CacheKeyBuilder.boardById(boardId));
            logger.debug("Invalidated board cache for ID: {}", boardId);
        } catch (Exception e) {
            logger.warn("Failed to invalidate board cache: {}", e.getMessage());
        }
    }

    private void invalidateMemberQueryCache(ObjectId accountId) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del(CacheKeyBuilder.boardsByMember(accountId));
            logger.debug("Invalidated boards by member cache for: {}", accountId);
        } catch (Exception e) {
            logger.warn("Failed to invalidate member query cache: {}", e.getMessage());
        }
    }

    private void invalidateOwnerQueryCache(ObjectId ownerId) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del(CacheKeyBuilder.boardsByOwner(ownerId));
            logger.debug("Invalidated boards by owner cache for: {}", ownerId);
        } catch (Exception e) {
            logger.warn("Failed to invalidate owner query cache: {}", e.getMessage());
        }
    }

    private void invalidatePostsByBoardCache(ObjectId boardId) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del(CacheKeyBuilder.postsByBoard(boardId));
            logger.debug("Invalidated posts by board cache for: {}", boardId);
        } catch (Exception e) {
            logger.warn("Failed to invalidate posts by board cache: {}", e.getMessage());
        }
    }

    private void invalidateQueryCaches(Board board) {
        if (board.getOwner() != null) {
            invalidateOwnerQueryCache(board.getOwner().getId());
            invalidateMemberQueryCache(board.getOwner().getId());
        }
    }

    public MongoBoardRepository getMongoRepository() {
        return mongoRepository;
    }
}
