package org.example;

import com.mongodb.client.MongoDatabase;
import org.example.Cache.CacheWarmer;
import org.example.Config.MongoDBConnectionManager;
import org.example.Config.RedisConnectionManager;
import org.example.Config.SchemaInitializer;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.example.Repositories.MongoPostRepository;
import org.example.Repositories.Cached.CachedAccountRepository;
import org.example.Repositories.Cached.CachedBoardRepository;
import org.example.Repositories.Cached.CachedPostRepository;
import org.example.Services.AccountService;
import org.example.Services.BoardService;
import org.example.Services.CommentService;
import org.example.Services.PostService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Application {
    private static final Logger logger = LoggerFactory.getLogger(Application.class);

    private final MongoDBConnectionManager mongoManager;
    private final RedisConnectionManager redisManager;
    private final CachedAccountRepository cachedAccountRepo;
    private final CachedBoardRepository cachedBoardRepo;
    private final CachedPostRepository cachedPostRepo;
    private final AccountService accountService;
    private final BoardService boardService;
    private final PostService postService;
    private final CommentService commentService;
    private final CacheWarmer cacheWarmer;

    public Application() {
        logger.info("Initializing application...");

        // Initialize MongoDB with replica set connection
        this.mongoManager = MongoDBConnectionManager.getInstance();
        MongoDatabase database = mongoManager.getDatabase();
        logger.info("MongoDB connection established");

        // Initialize schema
        SchemaInitializer.initializeSchema(database);

        // Initialize Redis (Sentinel-aware)
        this.redisManager = RedisConnectionManager.getInstance();

        // Verify Redis connection
        if (!redisManager.isHealthy()) {
            logger.warn("Redis connection unhealthy, but application will continue (fallback to MongoDB)");
        } else {
            logger.info("Redis connection healthy");
        }

        // Create MongoDB repositories
        MongoAccountRepository mongoAccountRepo = new MongoAccountRepository(database);
        MongoBoardRepository mongoBoardRepo = new MongoBoardRepository(database);
        MongoPostRepository mongoPostRepo = new MongoPostRepository(database);

        // Wrap with cache decorators
        this.cachedAccountRepo = new CachedAccountRepository(mongoAccountRepo, redisManager);
        this.cachedBoardRepo = new CachedBoardRepository(mongoBoardRepo, redisManager);
        this.cachedPostRepo = new CachedPostRepository(mongoPostRepo, redisManager);

        // Create services with cached repositories
        this.accountService = new AccountService(cachedAccountRepo, mongoManager.getMongoClient());
        this.boardService = new BoardService(cachedBoardRepo, cachedAccountRepo, cachedPostRepo, mongoManager.getMongoClient());
        this.postService = new PostService(cachedPostRepo, cachedAccountRepo, cachedBoardRepo);
        this.commentService = new CommentService(cachedPostRepo, cachedAccountRepo);

        // Create cache warmer
        this.cacheWarmer = new CacheWarmer(cachedBoardRepo, cachedAccountRepo);

        logger.info("Application initialized successfully");
    }

    public void warmCache() {
        cacheWarmer.warmCache();
    }

    public void warmCacheAsync() {
        cacheWarmer.warmCacheAsync();
    }

    public void shutdown() {
        logger.info("Shutting down application...");
        redisManager.close();
        mongoManager.close();
        logger.info("Application shutdown complete");
    }

    // Getters for services
    public AccountService getAccountService() {
        return accountService;
    }

    public BoardService getBoardService() {
        return boardService;
    }

    public PostService getPostService() {
        return postService;
    }

    public CommentService getCommentService() {
        return commentService;
    }

    // Getters for repositories (for testing)
    public CachedAccountRepository getCachedAccountRepo() {
        return cachedAccountRepo;
    }

    public CachedBoardRepository getCachedBoardRepo() {
        return cachedBoardRepo;
    }

    public CachedPostRepository getCachedPostRepo() {
        return cachedPostRepo;
    }

    public MongoDBConnectionManager getMongoManager() {
        return mongoManager;
    }

    public RedisConnectionManager getRedisManager() {
        return redisManager;
    }

    public static void main(String[] args) {
        Application app = new Application();

        logger.info("Application started successfully");
        logger.info("MongoDB: Replica Set rs0 (localhost:27017, localhost:27018, localhost:27019)");
        logger.info("Redis: Sentinel cluster on 192.168.18.59 (ports 6379-6381, sentinels 26379-26381)");
        logger.info("RedisInsight available: http://192.168.18.59:8001-8003");

        // Warm cache asynchronously
        app.warmCacheAsync();

        // Add shutdown hook
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("Shutdown hook triggered");
            app.shutdown();
        }));

        logger.info("Application ready");
    }
}
