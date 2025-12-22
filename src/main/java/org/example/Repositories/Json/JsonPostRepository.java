package org.example.Repositories.Json;

import com.fasterxml.jackson.core.JsonProcessingException;
import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.JsonSerializer;
import org.example.Cache.RedisJsonOperations;
import org.example.Entities.Account;
import org.example.Entities.Board;
import org.example.Entities.Post;
import org.example.Repositories.Interfaces.IAccountRepository;
import org.example.Repositories.Interfaces.IBoardRepository;
import org.example.Repositories.Interfaces.IPostJsonRepository;
import org.example.Repositories.Interfaces.IPostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

public class JsonPostRepository implements IPostJsonRepository {
    private static final Logger logger = LoggerFactory.getLogger(JsonPostRepository.class);

    private final IPostRepository postRepository;
    private final IBoardRepository boardRepository;
    private final IAccountRepository accountRepository;
    private final RedisJsonOperations redis;

    public JsonPostRepository(IPostRepository postRepository, IBoardRepository boardRepository,
                              IAccountRepository accountRepository, RedisJsonOperations redis) {
        this.postRepository = postRepository;
        this.boardRepository = boardRepository;
        this.accountRepository = accountRepository;
        this.redis = redis;
    }

    @Override
    public Optional<String> getByIdAsJson(ObjectId id) {
        String key = CacheKeyBuilder.postById(id);

        Optional<String> cached = redis.jsonGetRaw(key);
        if (cached.isPresent()) {
            logger.debug("Raw JSON cache HIT for post {}", id);
            return cached;
        }

        logger.debug("Raw JSON cache MISS for post {}", id);
        Post post = postRepository.getById(id);
        if (post == null) {
            return Optional.empty();
        }

        redis.jsonSet(key, post);
        return redis.jsonGetRaw(key);
    }

    @Override
    public String getAllAsJson() {
        List<Post> posts = postRepository.getAll();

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
        Board board = boardRepository.getById(boardId);
        if (board == null) {
            return "[]";
        }

        List<Post> posts = postRepository.getByBoard(board);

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
        Account creator = accountRepository.getById(creatorId);
        if (creator == null) {
            return "[]";
        }

        List<Post> posts = postRepository.getByCreator(creator);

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
        String key = CacheKeyBuilder.postById(postId);

        Optional<String> cached = redis.jsonGetRaw(key, "$.comments");
        if (cached.isPresent()) {
            logger.debug("Raw JSON cache HIT for post comments {}", postId);
            return cached;
        }

        Post post = postRepository.getById(postId);
        if (post == null) {
            return Optional.empty();
        }

        redis.jsonSet(key, post);
        return redis.jsonGetRaw(key, "$.comments");
    }
}
