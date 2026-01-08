package org.example.benchmark;

import com.mongodb.client.MongoDatabase;
import org.example.Config.MongoDBConnectionManager;
import org.example.Config.RedisConnectionManager;
import org.example.Entities.*;
import org.example.Repositories.*;
import org.openjdk.jmh.annotations.*;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@State(Scope.Benchmark)
@BenchmarkMode({Mode.Throughput, Mode.AverageTime})
@OutputTimeUnit(TimeUnit.MILLISECONDS)
public class RedisBenchmarkWithCache {
    private static final String TEST_PROPERTIES = "redis-test.properties";

    private MongoDatabase database;
    private MongoAccountRepository mongoAccountRepo;
    private MongoBoardRepository mongoBoardRepo;
    private MongoPostRepository mongoPostRepo;
    private RedisAccountRepository redisAccountRepo;
    private RedisBoardRepository redisBoardRepo;
    private RedisPostRepository redisPostRepo;

    private User testUser;
    private Board testBoard;
    private Post testPost;

    @Setup(Level.Trial)
    public void setup() {
        RedisConnectionManager.resetInstance();
        database = MongoDBConnectionManager.getInstance().getDatabase();
        mongoAccountRepo = new MongoAccountRepository(database);
        mongoBoardRepo = new MongoBoardRepository(database);
        mongoPostRepo = new MongoPostRepository(database);
        redisAccountRepo = new RedisAccountRepository(mongoAccountRepo, TEST_PROPERTIES);
        redisBoardRepo = new RedisBoardRepository(mongoBoardRepo, TEST_PROPERTIES);
        redisPostRepo = new RedisPostRepository(mongoPostRepo, TEST_PROPERTIES);

        // Clear any existing cache
        redisAccountRepo.clearAllCache();

        // Create test entities in MongoDB
        testUser = new User("benchmark_user_" + System.currentTimeMillis(),
                           "benchmark_" + System.currentTimeMillis() + "@example.com",
                           "password123");
        testUser.setCreatedAt(Instant.now());
        mongoAccountRepo.create(testUser);

        AccountSnapshot ownerSnapshot = AccountSnapshot.fromAccount(testUser);
        testBoard = new Board("BenchmarkBoard_" + System.currentTimeMillis(), ownerSnapshot);
        testBoard.setCreatedAt(Instant.now());
        mongoBoardRepo.create(testBoard);

        BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(testBoard);
        testPost = new Post("Benchmark content " + System.currentTimeMillis(), ownerSnapshot, boardSnapshot);
        testPost.setCreatedAt(Instant.now());
        mongoPostRepo.create(testPost);

        // Pre-populate cache explicitly
        redisAccountRepo.createInCache(testUser);
        redisBoardRepo.createInCache(testBoard);
        redisPostRepo.createInCache(testPost);

        // Warm up cache by doing multiple reads (ensures cache is hot)
        for (int i = 0; i < 100; i++) {
            redisAccountRepo.getById(testUser.getId());
            redisBoardRepo.getById(testBoard.getId());
            redisPostRepo.getById(testPost.getId());
        }

        System.out.println("Cache pre-warmed. Testing with cached entities.");
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        if (testPost != null && testPost.getId() != null) {
            mongoPostRepo.delete(testPost.getId());
        }
        if (testBoard != null && testBoard.getId() != null) {
            mongoBoardRepo.delete(testBoard.getId());
        }
        if (testUser != null && testUser.getId() != null) {
            mongoAccountRepo.delete(testUser.getId());
        }
        redisAccountRepo.clearAllCache();
    }

    @Benchmark
    public Account readAccountWithCache() {
        return redisAccountRepo.getById(testUser.getId());
    }

    @Benchmark
    public Board readBoardWithCache() {
        return redisBoardRepo.getById(testBoard.getId());
    }

    @Benchmark
    public Post readPostWithCache() {
        return redisPostRepo.getById(testPost.getId());
    }

    // JSON retrieval benchmarks - no deserialization overhead
    @Benchmark
    public String readAccountAsJsonFromRedis() {
        return redisAccountRepo.getByIdAsJson(testUser.getId());
    }

    @Benchmark
    public String readBoardAsJsonFromRedis() {
        return redisBoardRepo.getByIdAsJson(testBoard.getId());
    }

    @Benchmark
    public String readPostAsJsonFromRedis() {
        return redisPostRepo.getByIdAsJson(testPost.getId());
    }

    // MongoDB JSON retrieval for comparison
    @Benchmark
    public String readAccountAsJsonFromMongo() {
        return mongoAccountRepo.getByIdAsJson(testUser.getId());
    }

    @Benchmark
    public String readBoardAsJsonFromMongo() {
        return mongoBoardRepo.getByIdAsJson(testBoard.getId());
    }

    @Benchmark
    public String readPostAsJsonFromMongo() {
        return mongoPostRepo.getByIdAsJson(testPost.getId());
    }
}
