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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Extended benchmarks comparing efficiency of cache vs no-cache
 * on big data set (10k accounts, 1k boards, 50k posts)
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 10, time = 2)
@Fork(1)
public class ExtendedCacheBenchmark {

    private MongoDBConnectionManager mongoManager;
    private RedisConnectionManager redisManager;

    private MongoAccountRepository mongoAccountRepo;
    private CachedAccountRepository cachedAccountRepo;

    private MongoBoardRepository mongoBoardRepo;
    private CachedBoardRepository cachedBoardRepo;

    private MongoPostRepository mongoPostRepo;
    private CachedPostRepository cachedPostRepo;

    private DataGenerator dataGenerator;
    private List<ObjectId> accountIds;
    private List<ObjectId> boardIds;
    private List<ObjectId> postIds;
    private Random random;

    @Setup(Level.Trial)
    public void setup() {
        System.out.println("=== BENCHMARK SETUP START ===");

        // Initialize connections
        mongoManager = MongoDBConnectionManager.getInstance();
        MongoDatabase database = mongoManager.getDatabase();
        redisManager = RedisConnectionManager.getInstance();

        // Create repositories
        mongoAccountRepo = new MongoAccountRepository(database);
        mongoBoardRepo = new MongoBoardRepository(database);
        mongoPostRepo = new MongoPostRepository(database);

        cachedAccountRepo = new CachedAccountRepository(mongoAccountRepo, redisManager);
        cachedBoardRepo = new CachedBoardRepository(mongoBoardRepo, redisManager);
        cachedPostRepo = new CachedPostRepository(mongoPostRepo, redisManager);

        // Generate test data
        System.out.println("Generating test data...");
        dataGenerator = new DataGenerator(database);
        dataGenerator.generateAllData();

        // Extract IDs for random access
        accountIds = new ArrayList<>();
        for (Account account : dataGenerator.getCreatedAccounts()) {
            accountIds.add(account.getId());
        }

        boardIds = new ArrayList<>();
        for (Board board : dataGenerator.getCreatedBoards()) {
            boardIds.add(board.getId());
        }

        postIds = new ArrayList<>();
        for (Post post : dataGenerator.getCreatedPosts()) {
            postIds.add(post.getId());
        }

        random = new Random(42);

        // Pre-warm cache with 10% of data
        System.out.println("Warming up cache with 10% of data...");
        for (int i = 0; i < accountIds.size() / 10; i++) {
            cachedAccountRepo.getById(accountIds.get(i));
        }
        for (int i = 0; i < boardIds.size() / 10; i++) {
            cachedBoardRepo.getById(boardIds.get(i));
        }
        for (int i = 0; i < postIds.size() / 10; i++) {
            cachedPostRepo.getById(postIds.get(i));
        }

        System.out.println("=== BENCHMARK SETUP COMPLETE ===");
        System.out.println("Accounts: " + accountIds.size());
        System.out.println("Boards: " + boardIds.size());
        System.out.println("Posts: " + postIds.size());
    }

    @TearDown(Level.Trial)
    public void teardown() {
        System.out.println("=== BENCHMARK TEARDOWN START ===");

        dataGenerator.cleanupAllData();

        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.flushDB();
        }

        MongoDBConnectionManager.resetInstance();
        RedisConnectionManager.resetInstance();

        System.out.println("=== BENCHMARK TEARDOWN COMPLETE ===");
    }

    // ==================== ACCOUNT BENCHMARKS ====================

    @Benchmark
    public Account randomAccount_CacheHot() {
        // 90% probability of cache hit (simulating hot data)
        ObjectId id = accountIds.get(random.nextInt(accountIds.size() / 10));
        return cachedAccountRepo.getById(id);
    }

    @Benchmark
    public Account randomAccount_CacheCold() {
        // Random account (mixed hit/miss)
        ObjectId id = accountIds.get(random.nextInt(accountIds.size()));
        return cachedAccountRepo.getById(id);
    }

    @Benchmark
    public Account randomAccount_NoCache() {
        ObjectId id = accountIds.get(random.nextInt(accountIds.size()));
        return mongoAccountRepo.getById(id);
    }

    @Benchmark
    public Account accountByEmail_CacheHit() {
        // Pre-cached email
        int index = random.nextInt(accountIds.size() / 10);
        Account account = dataGenerator.getCreatedAccounts().get(index);
        return cachedAccountRepo.getByEmail(account.getEmail());
    }

    @Benchmark
    public Account accountByEmail_NoCache() {
        int index = random.nextInt(accountIds.size());
        Account account = dataGenerator.getCreatedAccounts().get(index);
        return mongoAccountRepo.getByEmail(account.getEmail());
    }

    // ==================== BOARD BENCHMARKS ====================

    @Benchmark
    public Board randomBoard_CacheHot() {
        ObjectId id = boardIds.get(random.nextInt(boardIds.size() / 10));
        return cachedBoardRepo.getById(id);
    }

    @Benchmark
    public Board randomBoard_CacheCold() {
        ObjectId id = boardIds.get(random.nextInt(boardIds.size()));
        return cachedBoardRepo.getById(id);
    }

    @Benchmark
    public Board randomBoard_NoCache() {
        ObjectId id = boardIds.get(random.nextInt(boardIds.size()));
        return mongoBoardRepo.getById(id);
    }

    @Benchmark
    public List<Board> boardsByMember_CacheHit() {
        // Popular user (in cache)
        ObjectId accountId = accountIds.get(random.nextInt(accountIds.size() / 10));
        return cachedBoardRepo.getBoardsByMember(accountId);
    }

    @Benchmark
    public List<Board> boardsByMember_NoCache() {
        ObjectId accountId = accountIds.get(random.nextInt(accountIds.size()));
        return mongoBoardRepo.getBoardsByMember(accountId);
    }

    // ==================== POST BENCHMARKS ====================

    @Benchmark
    public Post randomPost_CacheHot() {
        ObjectId id = postIds.get(random.nextInt(postIds.size() / 10));
        return cachedPostRepo.getById(id);
    }

    @Benchmark
    public Post randomPost_CacheCold() {
        ObjectId id = postIds.get(random.nextInt(postIds.size()));
        return cachedPostRepo.getById(id);
    }

    @Benchmark
    public Post randomPost_NoCache() {
        ObjectId id = postIds.get(random.nextInt(postIds.size()));
        return mongoPostRepo.getById(id);
    }

    @Benchmark
    public List<Post> postsByBoard_CacheHit() {
        Board board = dataGenerator.getCreatedBoards().get(random.nextInt(100));
        return cachedPostRepo.getByBoard(board);
    }

    @Benchmark
    public List<Post> postsByBoard_NoCache() {
        Board board = dataGenerator.getCreatedBoards().get(random.nextInt(boardIds.size()));
        return mongoPostRepo.getByBoard(board);
    }

    // ==================== WRITE OPERATIONS ====================

    @Benchmark
    public void accountUpdate_WithCache() {
        Account account = cachedAccountRepo.getById(accountIds.get(random.nextInt(100)));
        if (account != null) {
            account.setUsername("updated_" + random.nextInt(1000));
            cachedAccountRepo.update(account);
        }
    }

    @Benchmark
    public void accountUpdate_NoCache() {
        Account account = mongoAccountRepo.getById(accountIds.get(random.nextInt(100)));
        if (account != null) {
            account.setUsername("updated_" + random.nextInt(1000));
            mongoAccountRepo.update(account);
        }
    }

    public static void main(String[] args) throws RunnerException {
        Options opt = new OptionsBuilder()
                .include(ExtendedCacheBenchmark.class.getSimpleName())
                .forks(1)
                .build();
        new Runner(opt).run();
    }
}