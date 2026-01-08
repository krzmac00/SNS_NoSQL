package org.example.Repositories;

import org.bson.types.ObjectId;
import org.example.Entities.Account;
import org.example.Entities.Board;
import org.example.Entities.Comment;
import org.example.Entities.Post;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

public class RedisPostRepository extends AbstractRedisRepository {
    private static final Logger logger = LoggerFactory.getLogger(RedisPostRepository.class);
    private static final String CACHE_PREFIX = "post:";

    private final MongoPostRepository mongoRepository;

    public RedisPostRepository(MongoPostRepository mongoRepository) {
        super();
        this.mongoRepository = mongoRepository;
    }

    public RedisPostRepository(MongoPostRepository mongoRepository, String propertiesFile) {
        super(propertiesFile);
        this.mongoRepository = mongoRepository;
    }

    public void create(Post post) {
        mongoRepository.create(post);
        cachePost(post);
    }

    public Post getById(ObjectId id) {
        if (id == null) {
            return null;
        }

        String cacheKey = CACHE_PREFIX + id.toHexString();
        Post cached = getFromCache(cacheKey, Post.class);
        if (cached != null) {
            return cached;
        }

        Post post = mongoRepository.getById(id);
        if (post != null) {
            cachePost(post);
        }
        return post;
    }

    public List<Post> getAll() {
        return mongoRepository.getAll();
    }

    public boolean update(Post post) {
        boolean success = mongoRepository.update(post);
        if (success) {
            invalidatePost(post.getId());
            cachePost(post);
        }
        return success;
    }

    public boolean delete(ObjectId id) {
        boolean success = mongoRepository.delete(id);
        if (success) {
            invalidatePost(id);
        }
        return success;
    }

    public List<Post> getByBoard(Board board) {
        return mongoRepository.getByBoard(board);
    }

    public List<Post> getByCreator(Account creator) {
        return mongoRepository.getByCreator(creator);
    }

    public boolean addComment(ObjectId postId, Comment comment) {
        boolean success = mongoRepository.addComment(postId, comment);
        if (success) {
            invalidatePost(postId);
        }
        return success;
    }

    public boolean updateComment(ObjectId postId, ObjectId commentId, String content) {
        boolean success = mongoRepository.updateComment(postId, commentId, content);
        if (success) {
            invalidatePost(postId);
        }
        return success;
    }

    public boolean deleteComment(ObjectId postId, ObjectId commentId) {
        boolean success = mongoRepository.deleteComment(postId, commentId);
        if (success) {
            invalidatePost(postId);
        }
        return success;
    }

    public boolean deleteByBoard(Board board) {
        boolean success = mongoRepository.deleteByBoard(board);
        if (success) {
            clearCacheByPattern(CACHE_PREFIX + "*");
        }
        return success;
    }

    public boolean deleteByCreator(Account creator) {
        boolean success = mongoRepository.deleteByCreator(creator);
        if (success) {
            clearCacheByPattern(CACHE_PREFIX + "*");
        }
        return success;
    }

    private void cachePost(Post post) {
        if (post == null || post.getId() == null) {
            return;
        }
        String cacheKey = CACHE_PREFIX + post.getId().toHexString();
        saveToCache(cacheKey, post, postTtl);
    }

    private void invalidatePost(ObjectId postId) {
        if (postId == null) {
            return;
        }
        deleteFromCache(CACHE_PREFIX + postId.toHexString());
    }

    public void createInCache(Post post) {
        cachePost(post);
    }

    public void deleteFromCacheById(ObjectId id) {
        invalidatePost(id);
    }

    public MongoPostRepository getMongoRepository() {
        return mongoRepository;
    }

    public String getByIdAsJson(ObjectId id) {
        if (id == null) {
            return null;
        }
        return getJsonFromCache(CACHE_PREFIX + id.toHexString());
    }
}
