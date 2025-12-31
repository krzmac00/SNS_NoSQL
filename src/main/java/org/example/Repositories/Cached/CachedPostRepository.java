package org.example.Repositories.Cached;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.JsonSerializer;
import org.example.Cache.RedisJsonOperations;
import org.example.Entities.Account;
import org.example.Entities.Board;
import org.example.Entities.Comment;
import org.example.Entities.Post;
import org.example.Repositories.Interfaces.IAccountRepository;
import org.example.Repositories.Interfaces.IBoardRepository;
import org.example.Repositories.Interfaces.IPostJsonRepository;
import org.example.Repositories.Interfaces.IPostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

public class CachedPostRepository implements IPostRepository, IPostJsonRepository {
    private static final Logger logger = LoggerFactory.getLogger(CachedPostRepository.class);

    private final IPostRepository delegate;
    private final RedisJsonOperations redis;
    private final long ttlSeconds;
    private IBoardRepository boardRepository;
    private IAccountRepository accountRepository;

    public CachedPostRepository(IPostRepository delegate, RedisJsonOperations redis) {
        this(delegate, redis, 1800); // 30 min default for posts
    }

    public CachedPostRepository(IPostRepository delegate, RedisJsonOperations redis, long ttlSeconds) {
        this.delegate = delegate;
        this.redis = redis;
        this.ttlSeconds = ttlSeconds;
    }

    public void setBoardRepository(IBoardRepository boardRepository) {
        this.boardRepository = boardRepository;
    }

    public void setAccountRepository(IAccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Override
    public void create(Post post) {
        delegate.create(post);

        if (post.getId() != null) {
            cachePost(post);
            invalidateListCaches(post);
        }
    }

    @Override
    public Post getById(ObjectId id) {
        String key = CacheKeyBuilder.postById(id);

        Optional<Post> cached = redis.jsonGet(key, Post.class);
        if (cached.isPresent()) {
            logger.debug("Cache HIT for post {}", id);
            return cached.get();
        }

        logger.debug("Cache MISS for post {}", id);
        Post post = delegate.getById(id);

        if (post != null) {
            cachePost(post);
        }

        return post;
    }

    @Override
    public List<Post> getAll() {
        List<Post> posts = delegate.getAll();

        for (Post post : posts) {
            cachePost(post);
        }

        return posts;
    }

    @Override
    public boolean update(Post post) {
        boolean success = delegate.update(post);

        if (success) {
            cachePost(post);
        }

        return success;
    }

    @Override
    public boolean delete(ObjectId id) {
        Post post = getById(id);

        boolean success = delegate.delete(id);

        if (success && post != null) {
            invalidatePost(post);
        }

        return success;
    }

    @Override
    public List<Post> getByBoard(Board board) {
        List<Post> posts = delegate.getByBoard(board);

        for (Post post : posts) {
            cachePost(post);
        }

        return posts;
    }

    @Override
    public List<Post> getByCreator(Account creator) {
        List<Post> posts = delegate.getByCreator(creator);

        for (Post post : posts) {
            cachePost(post);
        }

        return posts;
    }

    @Override
    public boolean addComment(ObjectId postId, Comment comment) {
        boolean success = delegate.addComment(postId, comment);

        if (success) {
            // Invalidate cache - next read will refresh with updated data
            refreshCache(postId);
        }

        return success;
    }

    @Override
    public boolean updateComment(ObjectId postId, ObjectId commentId, String content) {
        boolean success = delegate.updateComment(postId, commentId, content);

        if (success) {
            refreshCache(postId);
        }

        return success;
    }

    @Override
    public boolean deleteComment(ObjectId postId, ObjectId commentId) {
        boolean success = delegate.deleteComment(postId, commentId);

        if (success) {
            refreshCache(postId);
        }

        return success;
    }

    @Override
    public boolean deleteByBoard(Board board) {
        List<Post> posts = delegate.getByBoard(board);

        boolean success = delegate.deleteByBoard(board);

        if (success) {
            for (Post post : posts) {
                invalidatePost(post);
            }
        }

        return success;
    }

    @Override
    public boolean deleteByCreator(Account creator) {
        List<Post> posts = delegate.getByCreator(creator);

        boolean success = delegate.deleteByCreator(creator);

        if (success) {
            for (Post post : posts) {
                invalidatePost(post);
            }
        }

        return success;
    }

    private void cachePost(Post post) {
        if (!redis.isAvailable()) return;

        String key = CacheKeyBuilder.postById(post.getId());
        redis.jsonSet(key, post, ttlSeconds);
    }

    private void invalidatePost(Post post) {
        redis.jsonDel(CacheKeyBuilder.postById(post.getId()));
        redis.jsonDel(CacheKeyBuilder.postsByBoard(post.getBoard().getId()));
        redis.jsonDel(CacheKeyBuilder.postsByCreator(post.getCreator().getId()));
    }

    private void invalidateListCaches(Post post) {
        redis.jsonDel(CacheKeyBuilder.allPosts());
        redis.jsonDel(CacheKeyBuilder.postsByBoard(post.getBoard().getId()));
        redis.jsonDel(CacheKeyBuilder.postsByCreator(post.getCreator().getId()));
    }

    private void refreshCache(ObjectId postId) {
        redis.jsonDel(CacheKeyBuilder.postById(postId));
    }

    // IPostJsonRepository implementation

    @Override
    public Optional<String> getByIdAsJson(ObjectId id) {
        String key = CacheKeyBuilder.postById(id);

        Optional<String> cached = redis.jsonGetRaw(key);
        if (cached.isPresent()) {
            logger.debug("Raw JSON cache HIT for post {}", id);
            return cached;
        }

        logger.debug("Raw JSON cache MISS for post {}", id);
        Post post = delegate.getById(id);
        if (post == null) {
            return Optional.empty();
        }

        // Serialize once, cache and return directly (no double-read)
        try {
            String json = JsonSerializer.serialize(post);
            redis.jsonSet(key, post, ttlSeconds);
            return Optional.of(json);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize post {}: {}", id, e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public String getAllAsJson() {
        List<Post> posts = delegate.getAll();

        for (Post post : posts) {
            String key = CacheKeyBuilder.postById(post.getId());
            redis.jsonSet(key, post);
        }

        try {
            return JsonSerializer.serialize(posts);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize posts list: {}", e.getMessage());
            return "[]";
        }
    }

    @Override
    public String getByBoardAsJson(ObjectId boardId) {
        if (boardRepository == null) {
            logger.warn("Board repository not set, cannot get posts by board as JSON");
            return "[]";
        }

        Board board = boardRepository.getById(boardId);
        if (board == null) {
            return "[]";
        }

        List<Post> posts = delegate.getByBoard(board);

        for (Post post : posts) {
            String key = CacheKeyBuilder.postById(post.getId());
            redis.jsonSet(key, post);
        }

        try {
            return JsonSerializer.serialize(posts);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize posts by board: {}", e.getMessage());
            return "[]";
        }
    }

    @Override
    public String getByCreatorAsJson(ObjectId creatorId) {
        if (accountRepository == null) {
            logger.warn("Account repository not set, cannot get posts by creator as JSON");
            return "[]";
        }

        Account creator = accountRepository.getById(creatorId);
        if (creator == null) {
            return "[]";
        }

        List<Post> posts = delegate.getByCreator(creator);

        for (Post post : posts) {
            String key = CacheKeyBuilder.postById(post.getId());
            redis.jsonSet(key, post);
        }

        try {
            return JsonSerializer.serialize(posts);
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize posts by creator: {}", e.getMessage());
            return "[]";
        }
    }

    @Override
    public Optional<String> getCommentsAsJson(ObjectId postId) {
        // Get full post and serialize comments array
        Post post = getById(postId);
        if (post == null) {
            return Optional.empty();
        }

        try {
            return Optional.of(JsonSerializer.serialize(post.getComments()));
        } catch (JsonProcessingException e) {
            logger.error("Failed to serialize post comments {}: {}", postId, e.getMessage());
            return Optional.empty();
        }
    }
}
