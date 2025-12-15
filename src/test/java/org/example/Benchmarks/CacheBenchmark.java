package org.example.Benchmarks;

import com.mongodb.client.MongoDatabase;
import org.bson.types.ObjectId;
import org.example.Config.MongoDBConnectionManager;
import org.example.Config.RedisConnectionManager;
import org.example.Entities.*;
import org.example.Repositories.Cached.CachedAccountRepository;
import org.example.Repositories.Cached.CachedBoardRepository;
import org.example.Repositories.Cached.CachedPostRepository;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.example.Repositories.MongoPostRepository;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import redis.clients.jedis.Jedis;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class CacheBenchmark {

    private MongoDBConnectionManager mongoManager;
    private RedisConnectionManager redisManager;
    private MongoAccountRepository mongoAccountRepo;
    private CachedAccountRepository cachedAccountRepo;
    private MongoBoardRepository mongoBoardRepo;
    private CachedBoardRepository cachedBoardRepo;
    private MongoPostRepository mongoPostRepo;
    private CachedPostRepository cachedPostRepo;

    private ObjectId testAccountId;
    private String testEmail;
    private ObjectId testBoardId;
    private ObjectId testPostId;

    @Setup(Level.Trial)
    public void setup() {
        // Initialize MongoDB
        mongoManager = MongoDBConnectionManager.getInstance();
        MongoDatabase database = mongoManager.getDatabase();

        // Initialize Redis
        redisManager = RedisConnectionManager.getInstance();

        // Create MongoDB repositories
        mongoAccountRepo = new MongoAccountRepository(database);
        mongoBoardRepo = new MongoBoardRepository(database);
        mongoPostRepo = new MongoPostRepository(database);

        // Create cached repositories
        cachedAccountRepo = new CachedAccountRepository(mongoAccountRepo, redisManager);
        cachedBoardRepo = new CachedBoardRepository(mongoBoardRepo, redisManager);
        cachedPostRepo = new CachedPostRepository(mongoPostRepo, redisManager);

        // Create test data
        User testAccount = new User("benchmark_user", "benchmark@example.com", "password123");
        testAccount.setCreatedAt(Instant.now());
        mongoAccountRepo.create(testAccount);
        testAccountId = testAccount.getId();
        testEmail = testAccount.getEmail();

        // Create test board
        AccountSnapshot ownerSnapshot = AccountSnapshot.fromAccount(testAccount);
        Board testBoard = new Board("Benchmark Board", ownerSnapshot);
        testBoard.setCreatedAt(Instant.now());
        BoardMember ownerMember = BoardMember.fromAccount(testAccount, Instant.now());
        testBoard.addMember(ownerMember);
        mongoBoardRepo.create(testBoard);
        testBoardId = testBoard.getId();

        // Create test post
        BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(testBoard);
        Post testPost = new Post("Benchmark post content", ownerSnapshot, boardSnapshot);
        testPost.setCreatedAt(Instant.now());
        mongoPostRepo.create(testPost);
        testPostId = testPost.getId();

        // Warm up cache for cache hit benchmarks
        cachedAccountRepo.getById(testAccountId);
        cachedAccountRepo.getByEmail(testEmail);
        cachedBoardRepo.getById(testBoardId);
        cachedPostRepo.getById(testPostId);
    }

    @TearDown(Level.Trial)
    public void teardown() {
        // Clean up test data
        try {
            mongoPostRepo.delete(testPostId);
            mongoBoardRepo.delete(testBoardId);
            mongoAccountRepo.delete(testAccountId);

            // Clear Redis cache
            try (Jedis jedis = redisManager.getConnection(true)) {
                jedis.flushDB();
            }
        } catch (Exception e) {
            System.err.println("Cleanup error: " + e.getMessage());
        }

        // Close connections
        MongoDBConnectionManager.resetInstance();
        RedisConnectionManager.resetInstance();
    }

    // ==================== Account Benchmarks ====================

    @Benchmark
    public Account getAccountById_CacheHit() {
        return cachedAccountRepo.getById(testAccountId);
    }

    @Benchmark
    public Account getAccountById_CacheMiss() {
        // Invalidate cache before each iteration
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del("account:id:" + testAccountId.toHexString());
            jedis.del("account:email:" + testEmail);
        }
        return cachedAccountRepo.getById(testAccountId);
    }

    @Benchmark
    public Account getAccountById_MongoDBDirect() {
        return mongoAccountRepo.getById(testAccountId);
    }

    @Benchmark
    public Account getAccountByEmail_CacheHit() {
        return cachedAccountRepo.getByEmail(testEmail);
    }

    @Benchmark
    public Account getAccountByEmail_CacheMiss() {
        // Invalidate cache before each iteration
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del("account:id:" + testAccountId.toHexString());
            jedis.del("account:email:" + testEmail);
        }
        return cachedAccountRepo.getByEmail(testEmail);
    }

    @Benchmark
    public Account getAccountByEmail_MongoDBDirect() {
        return mongoAccountRepo.getByEmail(testEmail);
    }

    // ==================== Board Benchmarks ====================

    @Benchmark
    public Board getBoardById_CacheHit() {
        return cachedBoardRepo.getById(testBoardId);
    }

    @Benchmark
    public Board getBoardById_CacheMiss() {
        // Invalidate cache before each iteration
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del("board:id:" + testBoardId.toHexString());
        }
        return cachedBoardRepo.getById(testBoardId);
    }

    @Benchmark
    public Board getBoardById_MongoDBDirect() {
        return mongoBoardRepo.getById(testBoardId);
    }

    // ==================== Post Benchmarks ====================

    @Benchmark
    public Post getPostById_CacheHit() {
        return cachedPostRepo.getById(testPostId);
    }

    @Benchmark
    public Post getPostById_CacheMiss() {
        // Invalidate cache before each iteration
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del("post:id:" + testPostId.toHexString());
        }
        return cachedPostRepo.getById(testPostId);
    }

    @Benchmark
    public Post getPostById_MongoDBDirect() {
        return mongoPostRepo.getById(testPostId);
    }

    public static void main(String[] args) throws RunnerException {
        Options opt = new OptionsBuilder()
                .include(CacheBenchmark.class.getSimpleName())
                .forks(1)
                .build();
        new Runner(opt).run();
    }
}
