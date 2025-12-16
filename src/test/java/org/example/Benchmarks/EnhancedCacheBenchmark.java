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
import org.openjdk.jmh.results.RunResult;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import redis.clients.jedis.Jedis;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Enhanced benchmark with realistic data volume and statistics
 * Tests cache performance with 10,000 records
 */
@State(Scope.Benchmark)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 10, time = 2)
@Fork(1)
public class EnhancedCacheBenchmark {

    private MongoDBConnectionManager mongoManager;
    private RedisConnectionManager redisManager;
    private MongoAccountRepository mongoAccountRepo;
    private CachedAccountRepository cachedAccountRepo;
    private MongoBoardRepository mongoBoardRepo;
    private CachedBoardRepository cachedBoardRepo;
    private MongoPostRepository mongoPostRepo;
    private CachedPostRepository cachedPostRepo;

    // Test data pools
    private List<ObjectId> accountIds;
    private List<String> accountEmails;
    private List<ObjectId> boardIds;
    private List<ObjectId> postIds;

    // Configuration
    private static final int NUM_ACCOUNTS = 10_000;
    private static final int NUM_BOARDS = 2_000;
    private static final int NUM_POSTS = 5_000;
    private static final int MEMBERS_PER_BOARD = 10;
    private static final int POSTS_PER_BOARD = 5;

    @Setup(Level.Trial)
    public void setup() {
        System.out.println("=".repeat(80));
        System.out.println("ENHANCED CACHE BENCHMARK - SETUP");
        System.out.println("=".repeat(80));

        long startTime = System.currentTimeMillis();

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

        // Initialize data pools
        accountIds = new ArrayList<>();
        accountEmails = new ArrayList<>();
        boardIds = new ArrayList<>();
        postIds = new ArrayList<>();

        System.out.println("\n[1/3] Creating " + NUM_ACCOUNTS + " test accounts...");
        createTestAccounts();

        System.out.println("[2/3] Creating " + NUM_BOARDS + " test boards with members...");
        createTestBoards();

        System.out.println("[3/3] Creating " + NUM_POSTS + " test posts...");
        createTestPosts();

        // Warm up cache with 10% of data (popular items)
        System.out.println("\n[CACHE] Warming cache with top 10% popular items...");
        warmupCache();

        long duration = System.currentTimeMillis() - startTime;
        System.out.println("\n" + "=".repeat(80));
        System.out.println("SETUP COMPLETED in " + duration + "ms");
        System.out.println("Total records: Accounts=" + NUM_ACCOUNTS + ", Boards=" + NUM_BOARDS + ", Posts=" + NUM_POSTS);
        System.out.println("=".repeat(80) + "\n");
    }

    private void createTestAccounts() {
        for (int i = 0; i < NUM_ACCOUNTS; i++) {
            User account = new User(
                    "user_" + i,
                    "user_" + i + "@benchmark.com",
                    "password123"
            );
            account.setCreatedAt(Instant.now());

            mongoAccountRepo.create(account);
            accountIds.add(account.getId());
            accountEmails.add(account.getEmail());

            if ((i + 1) % 1000 == 0) {
                System.out.println("  Created " + (i + 1) + " accounts...");
            }
        }
    }

    private void createTestBoards() {
        for (int i = 0; i < NUM_BOARDS; i++) {
            // Random owner
            ObjectId ownerId = accountIds.get(ThreadLocalRandom.current().nextInt(accountIds.size()));
            Account owner = mongoAccountRepo.getById(ownerId);

            AccountSnapshot ownerSnapshot = AccountSnapshot.fromAccount(owner);
            Board board = new Board("Board_" + i, ownerSnapshot);
            board.setCreatedAt(Instant.now());

            // Add random members
            Set<ObjectId> memberIds = new HashSet<>();
            memberIds.add(ownerId); // Owner is always a member

            while (memberIds.size() < Math.min(MEMBERS_PER_BOARD, accountIds.size())) {
                ObjectId memberId = accountIds.get(ThreadLocalRandom.current().nextInt(accountIds.size()));
                if (memberIds.add(memberId)) {
                    Account member = mongoAccountRepo.getById(memberId);
                    BoardMember boardMember = BoardMember.fromAccount(member, Instant.now());
                    board.addMember(boardMember);
                }
            }

            mongoBoardRepo.create(board);
            boardIds.add(board.getId());

            if ((i + 1) % 500 == 0) {
                System.out.println("  Created " + (i + 1) + " boards...");
            }
        }
    }

    private void createTestPosts() {
        for (int i = 0; i < NUM_POSTS; i++) {
            // Random board and check if creator is member
            ObjectId boardId = boardIds.get(ThreadLocalRandom.current().nextInt(boardIds.size()));
            Board board = mongoBoardRepo.getById(boardId);

            // Pick random member as creator
            List<BoardMember> members = board.getMembers();
            BoardMember randomMember = members.get(ThreadLocalRandom.current().nextInt(members.size()));

            AccountSnapshot creatorSnapshot = randomMember.getAccount();
            BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(board);

            Post post = new Post("Post content " + i + " with some text...", creatorSnapshot, boardSnapshot);
            post.setCreatedAt(Instant.now());

            // Add 0-3 comments randomly
            int numComments = ThreadLocalRandom.current().nextInt(4);
            for (int j = 0; j < numComments; j++) {
                BoardMember commenter = members.get(ThreadLocalRandom.current().nextInt(members.size()));
                Comment comment = new Comment("Comment " + j, commenter.getAccount());
                comment.setCreatedAt(Instant.now());
                post.addComment(comment);
            }

            mongoPostRepo.create(post);
            postIds.add(post.getId());

            if ((i + 1) % 1000 == 0) {
                System.out.println("  Created " + (i + 1) + " posts...");
            }
        }
    }

    private void warmupCache() {
        // Cache top 10% of accounts (simulating popular users)
        int warmupCount = NUM_ACCOUNTS / 10;
        for (int i = 0; i < warmupCount; i++) {
            cachedAccountRepo.getById(accountIds.get(i));
        }

        // Cache top 10% of boards
        warmupCount = NUM_BOARDS / 10;
        for (int i = 0; i < warmupCount; i++) {
            cachedBoardRepo.getById(boardIds.get(i));
        }

        // Cache top 10% of posts
        warmupCount = NUM_POSTS / 10;
        for (int i = 0; i < warmupCount; i++) {
            cachedPostRepo.getById(postIds.get(i));
        }

        System.out.println("  Cache warmed with ~10% of data");
    }

    @TearDown(Level.Trial)
    public void teardown() {
        System.out.println("\n" + "=".repeat(80));
        System.out.println("BENCHMARK TEARDOWN - Cleaning up...");
        System.out.println("=".repeat(80));

        try {
            // Delete all test data
            System.out.println("Deleting " + postIds.size() + " posts...");
            for (ObjectId postId : postIds) {
                mongoPostRepo.delete(postId);
            }

            System.out.println("Deleting " + boardIds.size() + " boards...");
            for (ObjectId boardId : boardIds) {
                mongoBoardRepo.delete(boardId);
            }

            System.out.println("Deleting " + accountIds.size() + " accounts...");
            for (ObjectId accountId : accountIds) {
                mongoAccountRepo.delete(accountId);
            }

            // Clear Redis
            System.out.println("Flushing Redis cache...");
            try (Jedis jedis = redisManager.getConnection(true)) {
                jedis.flushDB();
            }

            System.out.println("Cleanup completed!");
        } catch (Exception e) {
            System.err.println("Cleanup error: " + e.getMessage());
        }

        MongoDBConnectionManager.resetInstance();
        RedisConnectionManager.resetInstance();
        System.out.println("=".repeat(80) + "\n");
    }

    // Helper to get random item from cache-warmed region (top 10%)
    private ObjectId getRandomCachedAccountId() {
        return accountIds.get(ThreadLocalRandom.current().nextInt(NUM_ACCOUNTS / 10));
    }

    // Helper to get random item from non-cached region (bottom 90%)
    private ObjectId getRandomUncachedAccountId() {
        int index = NUM_ACCOUNTS / 10 + ThreadLocalRandom.current().nextInt(NUM_ACCOUNTS * 9 / 10);
        return accountIds.get(index);
    }

    // ==================== ACCOUNT BENCHMARKS ====================

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Account testAccount_CacheHit() {
        // Access popular accounts (top 10% - in cache)
        return cachedAccountRepo.getById(getRandomCachedAccountId());
    }

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Account testAccount_CacheMiss() {
        // Access less popular accounts (bottom 90% - likely not in cache)
        ObjectId id = getRandomUncachedAccountId();

        // Ensure cache miss by invalidating
        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del("account:id:" + id.toHexString());
        }

        return cachedAccountRepo.getById(id);
    }

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Account testAccount_MongoDBDirect() {
        // Direct MongoDB access (no cache)
        return mongoAccountRepo.getById(accountIds.get(
                ThreadLocalRandom.current().nextInt(accountIds.size())
        ));
    }

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Account testAccountByEmail_CacheHit() {
        String email = accountEmails.get(ThreadLocalRandom.current().nextInt(NUM_ACCOUNTS / 10));
        return cachedAccountRepo.getByEmail(email);
    }

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Account testAccountByEmail_CacheMiss() {
        int index = NUM_ACCOUNTS / 10 + ThreadLocalRandom.current().nextInt(NUM_ACCOUNTS * 9 / 10);
        String email = accountEmails.get(index);

        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del("account:email:" + email);
        }

        return cachedAccountRepo.getByEmail(email);
    }

    // ==================== BOARD BENCHMARKS ====================

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Board testBoard_CacheHit() {
        return cachedBoardRepo.getById(
                boardIds.get(ThreadLocalRandom.current().nextInt(NUM_BOARDS / 10))
        );
    }

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Board testBoard_CacheMiss() {
        int index = NUM_BOARDS / 10 + ThreadLocalRandom.current().nextInt(NUM_BOARDS * 9 / 10);
        ObjectId id = boardIds.get(index);

        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del("board:id:" + id.toHexString());
        }

        return cachedBoardRepo.getById(id);
    }

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Board testBoard_MongoDBDirect() {
        return mongoBoardRepo.getById(
                boardIds.get(ThreadLocalRandom.current().nextInt(boardIds.size()))
        );
    }

    // ==================== POST BENCHMARKS ====================

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Post testPost_CacheHit() {
        return cachedPostRepo.getById(
                postIds.get(ThreadLocalRandom.current().nextInt(NUM_POSTS / 10))
        );
    }

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Post testPost_CacheMiss() {
        int index = NUM_POSTS / 10 + ThreadLocalRandom.current().nextInt(NUM_POSTS * 9 / 10);
        ObjectId id = postIds.get(index);

        try (Jedis jedis = redisManager.getConnection(true)) {
            jedis.del("post:id:" + id.toHexString());
        }

        return cachedPostRepo.getById(id);
    }

    @Benchmark
    @BenchmarkMode(Mode.AverageTime)
    @OutputTimeUnit(TimeUnit.MICROSECONDS)
    public Post testPost_MongoDBDirect() {
        return mongoPostRepo.getById(
                postIds.get(ThreadLocalRandom.current().nextInt(postIds.size()))
        );
    }

    // ==================== MAIN METHOD ====================

    public static void main(String[] args) throws RunnerException {
        Options opt = new OptionsBuilder()
                .include(EnhancedCacheBenchmark.class.getSimpleName())
                .forks(1)
                .warmupIterations(5)
                .warmupTime(org.openjdk.jmh.runner.options.TimeValue.seconds(2))
                .measurementIterations(10)
                .measurementTime(org.openjdk.jmh.runner.options.TimeValue.seconds(2))
                .build();

        Collection<RunResult> results = new Runner(opt).run();

        // Print summary
        System.out.println("\n" + "=".repeat(100));
        System.out.println("BENCHMARK RESULTS SUMMARY");
        System.out.println("=".repeat(100));

        Map<String, Double> resultMap = new HashMap<>();
        for (RunResult result : results) {
            String benchmarkName = result.getPrimaryResult().getLabel();
            double score = result.getPrimaryResult().getScore(); // microseconds
            resultMap.put(benchmarkName, score);
        }

        printComparison("Account getById", resultMap,
                "testAccount_CacheHit", "testAccount_CacheMiss", "testAccount_MongoDBDirect");

        printComparison("Account getByEmail", resultMap,
                "testAccountByEmail_CacheHit", "testAccountByEmail_CacheMiss", null);

        printComparison("Board getById", resultMap,
                "testBoard_CacheHit", "testBoard_CacheMiss", "testBoard_MongoDBDirect");

        printComparison("Post getById", resultMap,
                "testPost_CacheHit", "testPost_CacheMiss", "testPost_MongoDBDirect");

        System.out.println("=".repeat(100));
    }

    private static void printComparison(String operation, Map<String, Double> results,
                                        String cacheHitKey, String cacheMissKey, String mongoKey) {
        System.out.println("\n" + operation + ":");
        System.out.println("-".repeat(100));

        Double cacheHit = findResult(results, cacheHitKey);
        Double cacheMiss = findResult(results, cacheMissKey);
        Double mongoDirect = findResult(results, mongoKey);

        if (cacheHit != null) {
            System.out.printf("  Cache HIT:        %8.2f μs%n", cacheHit);
        }
        if (cacheMiss != null) {
            System.out.printf("  Cache MISS:       %8.2f μs", cacheMiss);
            if (cacheHit != null) {
                System.out.printf("  (%.1fx slower)%n", cacheMiss / cacheHit);
            } else {
                System.out.println();
            }
        }
        if (mongoDirect != null) {
            System.out.printf("  MongoDB Direct:   %8.2f μs", mongoDirect);
            if (cacheHit != null) {
                System.out.printf("  (%.1fx slower)%n", mongoDirect / cacheHit);
            } else {
                System.out.println();
            }
        }

        if (cacheHit != null && mongoDirect != null) {
            double improvement = ((mongoDirect - cacheHit) / mongoDirect) * 100;
            System.out.printf("  → Cache improves performance by %.1f%%%n", improvement);
        }
    }

    private static Double findResult(Map<String, Double> results, String key) {
        if (key == null) return null;
        for (Map.Entry<String, Double> entry : results.entrySet()) {
            if (entry.getKey().contains(key)) {
                return entry.getValue();
            }
        }
        return null;
    }
}