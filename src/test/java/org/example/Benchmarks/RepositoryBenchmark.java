package org.example.Benchmarks;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.JsonSerializer;
import org.example.Cache.RedisJsonOperations;
import org.example.Config.IRedisConnectionProvider;
import org.example.Config.SchemaInitializer;
import org.example.Entities.*;
import org.example.Repositories.Cached.CachedAccountRepository;
import org.example.Repositories.Cached.CachedBoardRepository;
import org.example.Repositories.Cached.CachedPostRepository;
import org.example.Repositories.Mongo.MongoAccountRepository;
import org.example.Repositories.Mongo.MongoBoardRepository;
import org.example.Repositories.Mongo.MongoPostRepository;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.results.format.ResultFormatType;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import redis.clients.jedis.ConnectionPoolConfig;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.JedisClientConfig;
import redis.clients.jedis.JedisPooled;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Benchmark)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class RepositoryBenchmark {

    // MongoDB
    private MongoClient mongoClient;
    private MongoDatabase database;
    private MongoAccountRepository mongoAccountRepository;
    private MongoBoardRepository mongoBoardRepository;
    private MongoPostRepository mongoPostRepository;

    // Redis
    private JedisPooled jedisPooled;
    private RedisJsonOperations redisJsonOperations;

    // Cached repositories
    private CachedAccountRepository cachedAccountRepository;
    private CachedBoardRepository cachedBoardRepository;
    private CachedPostRepository cachedPostRepository;

    // Test data
    private ObjectId testAccountId;
    private ObjectId testBoardId;
    private ObjectId testPostId;

    // Pre-cached JSON strings for pure Redis GET benchmark
    private String accountCacheKey;
    private String boardCacheKey;
    private String postCacheKey;

    @Setup(Level.Trial)
    public void setup() {
        setupMongoDB();
        setupRedis();
        setupRepositories();
        createTestData();
        prepopulateCache();
    }

    private void prepopulateCache() {
        // Pre-populate cache once for cache hit benchmarks
        accountCacheKey = CacheKeyBuilder.accountById(testAccountId);
        boardCacheKey = CacheKeyBuilder.boardById(testBoardId);
        postCacheKey = CacheKeyBuilder.postById(testPostId);

        Account account = mongoAccountRepository.getById(testAccountId);
        Board board = mongoBoardRepository.getById(testBoardId);
        Post post = mongoPostRepository.getById(testPostId);

        if (account != null) redisJsonOperations.jsonSet(accountCacheKey, account, 3600);
        if (board != null) redisJsonOperations.jsonSet(boardCacheKey, board, 3600);
        if (post != null) redisJsonOperations.jsonSet(postCacheKey, post, 3600);
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        cleanupTestData();
        if (jedisPooled != null) {
            jedisPooled.close();
        }
        if (mongoClient != null) {
            mongoClient.close();
        }
    }

    private void setupMongoDB() {
        Properties properties = loadProperties("mongodb-test.properties");
        String connectionUri = properties.getProperty("connection.uri");
        String databaseName = properties.getProperty("database.name");

        mongoClient = MongoClients.create(connectionUri);
        database = mongoClient.getDatabase(databaseName);

        try {
            SchemaInitializer.initializeSchema(database);
        } catch (Exception e) {
            throw new RuntimeException(e.getMessage());
        }
    }

    private void setupRedis() {
        Properties properties = loadProperties("redis-test.properties");

        String host = properties.getProperty("redis.host", "localhost");
        int port = Integer.parseInt(properties.getProperty("redis.port", "6379"));
        String password = properties.getProperty("redis.password");

        ConnectionPoolConfig poolConfig = new ConnectionPoolConfig();
        poolConfig.setMaxTotal(Integer.parseInt(properties.getProperty("redis.maxTotal", "50")));
        poolConfig.setMaxIdle(Integer.parseInt(properties.getProperty("redis.maxIdle", "10")));
        poolConfig.setMinIdle(Integer.parseInt(properties.getProperty("redis.minIdle", "5")));
        poolConfig.setTestOnBorrow(true);
        poolConfig.setBlockWhenExhausted(true);

        HostAndPort hostAndPort = new HostAndPort(host, port);
        JedisClientConfig clientConfig = DefaultJedisClientConfig.builder()
                .password(password != null && !password.isEmpty() ? password : null)
                .build();

        jedisPooled = new JedisPooled(hostAndPort, clientConfig, poolConfig);

        redisJsonOperations = new RedisJsonOperations(new IRedisConnectionProvider() {
            @Override
            public JedisPooled getJedisPooled() {
                return jedisPooled;
            }

            @Override
            public boolean isHealthy() {
                try {
                    return "PONG".equals(jedisPooled.ping());
                } catch (Exception e) {
                    return false;
                }
            }
        });
    }

    private void setupRepositories() {
        // MongoDB repositories
        mongoAccountRepository = new MongoAccountRepository(database);
        mongoBoardRepository = new MongoBoardRepository(database);
        mongoPostRepository = new MongoPostRepository(database);

        // Cached repositories
        cachedAccountRepository = new CachedAccountRepository(mongoAccountRepository, redisJsonOperations);
        cachedBoardRepository = new CachedBoardRepository(mongoBoardRepository, redisJsonOperations);
        cachedPostRepository = new CachedPostRepository(mongoPostRepository, redisJsonOperations);

        // Set up cross-references for post repository
        cachedPostRepository.setBoardRepository(cachedBoardRepository);
        cachedPostRepository.setAccountRepository(cachedAccountRepository);
    }

    private void createTestData() {
        // Create test account
        User testAccount = new User("benchmarkUser", "benchmark@test.com", "password123");
        mongoAccountRepository.create(testAccount);
        testAccountId = testAccount.getId();

        // Create test board
        AccountSnapshot ownerSnapshot = AccountSnapshot.fromAccount(testAccount);
        Board testBoard = new Board("Benchmark Board", ownerSnapshot);
        mongoBoardRepository.create(testBoard);
        testBoardId = testBoard.getId();

        // Create test post
        BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(testBoard);
        Post testPost = new Post("Benchmark post content for performance testing", ownerSnapshot, boardSnapshot);
        mongoPostRepository.create(testPost);
        testPostId = testPost.getId();
    }

    private void cleanupTestData() {
        if (redisJsonOperations != null) {
            redisJsonOperations.deleteByPattern("sns:*");
        }
        if (mongoPostRepository != null && testPostId != null) {
            mongoPostRepository.delete(testPostId);
        }
        if (mongoBoardRepository != null && testBoardId != null) {
            mongoBoardRepository.delete(testBoardId);
        }
        if (mongoAccountRepository != null && testAccountId != null) {
            mongoAccountRepository.delete(testAccountId);
        }
    }

    private Properties loadProperties(String fileName) {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(fileName)) {
            if (input == null) {
                throw new RuntimeException("Unable to find " + fileName);
            }
            properties.load(input);
        } catch (IOException e) {
            throw new RuntimeException("Error loading " + fileName, e);
        }
        return properties;
    }


    // ==================== ACCOUNT BENCHMARKS ====================

    /**
     * Cache HIT: Data is pre-populated in Redis (no exists() check)
     * Pure Redis JSON.GET operation
     */
    @Benchmark
    public String accountGetById_CacheHit() {
        Optional<String> result = cachedAccountRepository.getByIdAsJson(testAccountId);
        return result.orElse("");
    }

    /**
     * Cache MISS: Fetch from MongoDB when not in cache (includes cache write)
     * Note: Invalidation is part of the measured operation to simulate real cache miss flow
     */
    @Benchmark
    public String accountGetById_CacheMiss() {
        invalidateAccountCache();
        Optional<String> result = cachedAccountRepository.getByIdAsJson(testAccountId);
        return result.orElse("");
    }

    /**
     * Direct MongoDB: No cache involved, serialize result to JSON
     */
    @Benchmark
    public String accountGetById_DirectMongo() throws JsonProcessingException {
        Account account = mongoAccountRepository.getById(testAccountId);
        return account != null ? JsonSerializer.serialize(account) : "";
    }

    /**
     * Pure Redis GET: Direct jedis call without repository abstraction
     * This isolates Redis performance from repository overhead
     */
    @Benchmark
    public String accountGetById_PureRedis() {
        Object result = jedisPooled.jsonGet(accountCacheKey);
        return result != null ? result.toString() : "";
    }


    // ==================== BOARD BENCHMARKS ====================

    @Benchmark
    public String boardGetById_CacheHit() {
        Optional<String> result = cachedBoardRepository.getByIdAsJson(testBoardId);
        return result.orElse("");
    }

    @Benchmark
    public String boardGetById_CacheMiss() {
        invalidateBoardCache();
        Optional<String> result = cachedBoardRepository.getByIdAsJson(testBoardId);
        return result.orElse("");
    }

    @Benchmark
    public String boardGetById_DirectMongo() throws JsonProcessingException {
        Board board = mongoBoardRepository.getById(testBoardId);
        return board != null ? JsonSerializer.serialize(board) : "";
    }

    @Benchmark
    public String boardGetById_PureRedis() {
        Object result = jedisPooled.jsonGet(boardCacheKey);
        return result != null ? result.toString() : "";
    }


    // ==================== POST BENCHMARKS ====================

    @Benchmark
    public String postGetById_CacheHit() {
        Optional<String> result = cachedPostRepository.getByIdAsJson(testPostId);
        return result.orElse("");
    }

    @Benchmark
    public String postGetById_CacheMiss() {
        invalidatePostCache();
        Optional<String> result = cachedPostRepository.getByIdAsJson(testPostId);
        return result.orElse("");
    }

    @Benchmark
    public String postGetById_DirectMongo() throws JsonProcessingException {
        Post post = mongoPostRepository.getById(testPostId);
        return post != null ? JsonSerializer.serialize(post) : "";
    }

    @Benchmark
    public String postGetById_PureRedis() {
        Object result = jedisPooled.jsonGet(postCacheKey);
        return result != null ? result.toString() : "";
    }

    // ==================== HELPER METHODS ====================

    private void invalidateAccountCache() {
        redisJsonOperations.jsonDel(accountCacheKey);
    }

    private void invalidateBoardCache() {
        redisJsonOperations.jsonDel(boardCacheKey);
    }

    private void invalidatePostCache() {
        redisJsonOperations.jsonDel(postCacheKey);
    }

    private void repopulateAccountCache() {
        Account account = mongoAccountRepository.getById(testAccountId);
        if (account != null) redisJsonOperations.jsonSet(accountCacheKey, account, 3600);
    }

    private void repopulateBoardCache() {
        Board board = mongoBoardRepository.getById(testBoardId);
        if (board != null) redisJsonOperations.jsonSet(boardCacheKey, board, 3600);
    }

    private void repopulatePostCache() {
        Post post = mongoPostRepository.getById(testPostId);
        if (post != null) redisJsonOperations.jsonSet(postCacheKey, post, 3600);
    }


    public static void main(String[] args) throws RunnerException {
        Options opt = new OptionsBuilder()
                .include(RepositoryBenchmark.class.getSimpleName())
                .resultFormat(ResultFormatType.JSON)
                .result("benchmark-results.json")
                .build();

        new Runner(opt).run();
    }
}
