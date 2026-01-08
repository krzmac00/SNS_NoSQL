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
public class RedisBenchmarkNoCache {
    private static final String TEST_PROPERTIES = "redis-test.properties";

    private MongoDatabase database;
    private MongoAccountRepository mongoAccountRepo;
    private MongoBoardRepository mongoBoardRepo;
    private MongoPostRepository mongoPostRepo;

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

        // Create test entities in MongoDB only (no cache)
        testUser = new User("benchmark_user_nocache_" + System.currentTimeMillis(),
                           "benchmark_nocache_" + System.currentTimeMillis() + "@example.com",
                           "password123");
        testUser.setCreatedAt(Instant.now());
        mongoAccountRepo.create(testUser);

        AccountSnapshot ownerSnapshot = AccountSnapshot.fromAccount(testUser);
        testBoard = new Board("BenchmarkBoardNoCache_" + System.currentTimeMillis(), ownerSnapshot);
        testBoard.setCreatedAt(Instant.now());
        mongoBoardRepo.create(testBoard);

        BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(testBoard);
        testPost = new Post("Benchmark content no cache " + System.currentTimeMillis(), ownerSnapshot, boardSnapshot);
        testPost.setCreatedAt(Instant.now());
        mongoPostRepo.create(testPost);

        // Warm up MongoDB connection pool
        for (int i = 0; i < 100; i++) {
            mongoAccountRepo.getById(testUser.getId());
            mongoBoardRepo.getById(testBoard.getId());
            mongoPostRepo.getById(testPost.getId());
        }

        System.out.println("MongoDB warmed up. Testing direct MongoDB reads.");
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
    }

    @Benchmark
    public Account readAccountNoCache() {
        return mongoAccountRepo.getById(testUser.getId());
    }

    @Benchmark
    public Board readBoardNoCache() {
        return mongoBoardRepo.getById(testBoard.getId());
    }

    @Benchmark
    public Post readPostNoCache() {
        return mongoPostRepo.getById(testPost.getId());
    }

    // JSON retrieval benchmarks - no deserialization overhead
    @Benchmark
    public String readAccountAsJson() {
        return mongoAccountRepo.getByIdAsJson(testUser.getId());
    }

    @Benchmark
    public String readBoardAsJson() {
        return mongoBoardRepo.getByIdAsJson(testBoard.getId());
    }

    @Benchmark
    public String readPostAsJson() {
        return mongoPostRepo.getByIdAsJson(testPost.getId());
    }
}
