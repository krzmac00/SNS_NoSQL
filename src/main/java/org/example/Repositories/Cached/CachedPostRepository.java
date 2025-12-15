package org.example.Repositories.Cached;

import com.fasterxml.jackson.core.type.TypeReference;
import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.RedisSerializer;
import org.example.Config.RedisConnectionManager;
import org.example.Entities.Account;
import org.example.Entities.Board;
import org.example.Entities.Comment;
import org.example.Entities.Post;
import org.example.Repositories.MongoPostRepository;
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

public class CachedPostRepository implements MongoRepository<Post> {
    private static final Logger logger = LoggerFactory.getLogger(CachedPostRepository.class);
    private final MongoPostRepository mongoRepository;
    private final RedisConnectionManager redisManager;
    private final RedisSerializer serializer;
    private final int ttl;
    private final int queryTtl;

    public CachedPostRepository(MongoPostRepository mongoRepository, RedisConnectionManager redisManager) {
        this.mongoRepository = mongoRepository;
        this.redisManager = redisManager;
        this.serializer = new RedisSerializer();
        this.ttl = loadTtl("cache.ttl.post", 900);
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
    public void create(Post post) {
        mongoRepository.create(post);

        // Cache the post (with comments and reactions)
        cachePost(post);

        // Invalidate query caches
        if (post.getBoard() != null) {
            invalidatePostsByBoardCache(post.getBoard().getId());
        }
        if (post.getCreator() != null) {
            invalidatePostsByCreatorCache(post.getCreator().getId());
        }
    }

    @Override
    public Post getById(ObjectId id) {
        // Try cache first
        try (Jedis jedis = redisManager.getConnection()) {
            String key = CacheKeyBuilder.postById(id);
            String cached = jedis.get(key);
            if (cached != null) {
                logger.debug("Cache hit for post ID: {}", id);
                return serializer.deserialize(cached, Post.class);
            }
        } catch (Exception e) {
            logger.warn("Redis error on getById, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss - query MongoDB
        logger.debug("Cache miss for post ID: {}", id);
        Post post = mongoRepository.getById(id);
        if (post != null) {
            cachePost(post);
        }
        return post;
    }

    @Override
    public List<Post> getAll() {
        // Don't cache getAll - too dynamic
        return mongoRepository.getAll();
    }

    @Override
    public boolean update(Post post) {
        boolean success = mongoRepository.update(post);
        if (success) {
            // Invalidate post cache only (content change)
            invalidatePostCache(post.getId());
        }
        return success;
    }

    @Override
    public boolean delete(ObjectId id) {
        // Get post to identify board and creator before deletion
        Post post = mongoRepository.getById(id);

        boolean success = mongoRepository.delete(id);
        if (success && post != null) {
            // Invalidate post cache
            invalidatePostCache(id);

            // Invalidate query caches
            if (post.getBoard() != null) {
                invalidatePostsByBoardCache(post.getBoard().getId());
            }
            if (post.getCreator() != null) {
                invalidatePostsByCreatorCache(post.getCreator().getId());
            }
        }
        return success;
    }

    public List<Post> getByBoard(Board board) {
        ObjectId boardId = board.getId();

        // Try to get cached post IDs
        try (Jedis jedis = redisManager.getConnection()) {
            String key = CacheKeyBuilder.postsByBoard(boardId);
            String cached = jedis.get(key);
            if (cached != null) {
                logger.debug("Cache hit for posts by board: {}", boardId);
                List<String> postIdStrings = serializer.deserialize(cached, new TypeReference<List<String>>() {});
                if (postIdStrings != null) {
                    List<Post> posts = new ArrayList<>();
                    for (String idStr : postIdStrings) {
                        Post post = getById(new ObjectId(idStr));
                        if (post != null) {
                            posts.add(post);
                        }
                    }
                    return posts;
                }
            }
        } catch (Exception e) {
            logger.warn("Redis error on getByBoard, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss - query MongoDB
        logger.debug("Cache miss for posts by board: {}", boardId);
        List<Post> posts = mongoRepository.getByBoard(board);

        // Cache post IDs
        cacheQueryResult(CacheKeyBuilder.postsByBoard(boardId), posts);

        // Cache each post individually
        for (Post post : posts) {
            cachePost(post);
        }

        return posts;
    }

    public List<Post> getByCreator(Account creator) {
        ObjectId creatorId = creator.getId();

        // Try to get cached post IDs
        try (Jedis jedis = redisManager.getConnection()) {
            String key = CacheKeyBuilder.postsByCreator(creatorId);
            String cached = jedis.get(key);
            if (cached != null) {
                logger.debug("Cache hit for posts by creator: {}", creatorId);
                List<String> postIdStrings = serializer.deserialize(cached, new TypeReference<List<String>>() {});
                if (postIdStrings != null) {
                    List<Post> posts = new ArrayList<>();
                    for (String idStr : postIdStrings) {
                        Post post = getById(new ObjectId(idStr));
                        if (post != null) {
                            posts.add(post);
                        }
                    }
                    return posts;
                }
            }
        } catch (Exception e) {
            logger.warn("Redis error on getByCreator, falling back to MongoDB: {}", e.getMessage());
        }

        // Cache miss - query MongoDB
        logger.debug("Cache miss for posts by creator: {}", creatorId);
        List<Post> posts = mongoRepository.getByCreator(creator);

        // Cache post IDs
        cacheQueryResult(CacheKeyBuilder.postsByCreator(creatorId), posts);

        // Cache each post individually
        for (Post post : posts) {
            cachePost(post);
        }

        return posts;
    }

    public boolean addComment(ObjectId postId, Comment comment) {
        boolean success = mongoRepository.addComment(postId, comment);
        if (success) {
            // Comments are embedded, so invalidate post cache
            invalidatePostCache(postId);
        }
        return success;
    }

    public boolean updateComment(ObjectId postId, ObjectId commentId, String content) {
        boolean success = mongoRepository.updateComment(postId, commentId, content);
        if (success) {
            // Comments are embedded, so invalidate post cache
            invalidatePostCache(postId);
        }
        return success;
    }

    public boolean deleteComment(ObjectId postId, ObjectId commentId) {
        boolean success = mongoRepository.deleteComment(postId, commentId);
        if (success) {
            // Comments are embedded, so invalidate post cache
            invalidatePostCache(postId);
        }
        return success;
    }

    public boolean deleteByBoard(Board board) {
        // Get all posts for this board first to invalidate individual caches
        List<Post> posts = mongoRepository.getByBoard(board);

        boolean success = mongoRepository.deleteByBoard(board);
        if (success) {
            // Invalidate individual post caches
            for (Post post : posts) {
                invalidatePostCache(post.getId());
                if (post.getCreator() != null) {
                    invalidatePostsByCreatorCache(post.getCreator().getId());
                }
            }
            // Invalidate board query cache
            invalidatePostsByBoardCache(board.getId());
        }
        return success;
    }

    public boolean deleteByCreator(Account creator) {
        // Get all posts for this creator first
        List<Post> posts = mongoRepository.getByCreator(creator);

        boolean success = mongoRepository.deleteByCreator(creator);
        if (success) {
            // Invalidate individual post caches
            for (Post post : posts) {
                invalidatePostCache(post.getId());
                if (post.getBoard() != null) {
                    invalidatePostsByBoardCache(post.getBoard().getId());
                }
            }
            // Invalidate creator query cache
            invalidatePostsByCreatorCache(creator.getId());
        }
        return success;
    }

    private void cachePost(Post post) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            // Cache the full post with comments and reactions
            String json = serializer.serialize(post);
            jedis.setex(CacheKeyBuilder.postById(post.getId()), ttl, json);
            logger.debug("Cached post {} (with comments)", post.getId());
        } catch (Exception e) {
            logger.warn("Failed to cache post: {}", e.getMessage());
        }
    }

    private void cacheQueryResult(String key, List<Post> posts) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            List<String> postIds = posts.stream()
                    .map(p -> p.getId().toHexString())
                    .collect(Collectors.toList());
            String json = serializer.serialize(postIds);
            jedis.setex(key, queryTtl, json);
            logger.debug("Cached query result for key: {}", key);
        } catch (Exception e) {
            logger.warn("Failed to cache query result: {}", e.getMessage());
        }
    }

    private void invalidatePostCache(ObjectId postId) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del(CacheKeyBuilder.postById(postId));
            logger.debug("Invalidated post cache for ID: {}", postId);
        } catch (Exception e) {
            logger.warn("Failed to invalidate post cache: {}", e.getMessage());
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

    private void invalidatePostsByCreatorCache(ObjectId creatorId) {
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del(CacheKeyBuilder.postsByCreator(creatorId));
            logger.debug("Invalidated posts by creator cache for: {}", creatorId);
        } catch (Exception e) {
            logger.warn("Failed to invalidate posts by creator cache: {}", e.getMessage());
        }
    }

    public MongoPostRepository getMongoRepository() {
        return mongoRepository;
    }
}
