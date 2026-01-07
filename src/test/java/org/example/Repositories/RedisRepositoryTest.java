package org.example.Repositories;

import com.mongodb.client.MongoDatabase;
import org.bson.types.ObjectId;
import org.example.Config.MongoDBConnectionManager;
import org.example.Config.RedisConnectionManager;
import org.example.Entities.*;
import org.junit.jupiter.api.*;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class RedisRepositoryTest {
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

    @BeforeAll
    public void setupAll() {
        database = MongoDBConnectionManager.getInstance().getDatabase();
        mongoAccountRepo = new MongoAccountRepository(database);
        mongoBoardRepo = new MongoBoardRepository(database);
        mongoPostRepo = new MongoPostRepository(database);
        redisAccountRepo = new RedisAccountRepository(mongoAccountRepo, TEST_PROPERTIES);
        redisBoardRepo = new RedisBoardRepository(mongoBoardRepo, TEST_PROPERTIES);
        redisPostRepo = new RedisPostRepository(mongoPostRepo, TEST_PROPERTIES);
    }

    @BeforeEach
    public void setup() {
        redisAccountRepo.clearAllCache();

        testUser = new User("testuser_" + System.currentTimeMillis(),
                           "test_" + System.currentTimeMillis() + "@example.com",
                           "password123");
        testUser.setCreatedAt(Instant.now());

        AccountSnapshot ownerSnapshot = new AccountSnapshot(new ObjectId(), testUser.getUsername(), testUser.getEmail());
        testBoard = new Board("TestBoard_" + System.currentTimeMillis(), ownerSnapshot);
        testBoard.setCreatedAt(Instant.now());

        BoardSnapshot boardSnapshot = new BoardSnapshot(new ObjectId(), testBoard.getName(), ownerSnapshot);
        testPost = new Post("Test content " + System.currentTimeMillis(), ownerSnapshot, boardSnapshot);
        testPost.setCreatedAt(Instant.now());
    }

    @AfterEach
    public void cleanup() {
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

    @AfterAll
    public void teardownAll() {
        RedisConnectionManager.resetInstance();
    }

    @Test
    @DisplayName("Account: Create and retrieve from cache")
    public void testAccountCreateAndCache() {
        redisAccountRepo.create(testUser);
        assertNotNull(testUser.getId());

        Account fromCache = redisAccountRepo.getById(testUser.getId());
        assertNotNull(fromCache);
        assertEquals(testUser.getUsername(), fromCache.getUsername());
        assertEquals(testUser.getEmail(), fromCache.getEmail());
    }

    @Test
    @DisplayName("Account: Cache miss falls back to MongoDB")
    public void testAccountCacheMissFallback() {
        mongoAccountRepo.create(testUser);
        assertNotNull(testUser.getId());

        Account fromRepo = redisAccountRepo.getById(testUser.getId());
        assertNotNull(fromRepo);
        assertEquals(testUser.getUsername(), fromRepo.getUsername());

        Account fromCache = redisAccountRepo.getById(testUser.getId());
        assertNotNull(fromCache);
        assertEquals(testUser.getUsername(), fromCache.getUsername());
    }

    @Test
    @DisplayName("Account: Get by email uses cache index")
    public void testAccountGetByEmail() {
        redisAccountRepo.create(testUser);

        Account byEmail = redisAccountRepo.getByEmail(testUser.getEmail());
        assertNotNull(byEmail);
        assertEquals(testUser.getId(), byEmail.getId());

        Account byEmailCached = redisAccountRepo.getByEmail(testUser.getEmail());
        assertNotNull(byEmailCached);
        assertEquals(testUser.getId(), byEmailCached.getId());
    }

    @Test
    @DisplayName("Account: Get by username uses cache index")
    public void testAccountGetByUsername() {
        redisAccountRepo.create(testUser);

        Account byUsername = redisAccountRepo.getByUsername(testUser.getUsername());
        assertNotNull(byUsername);
        assertEquals(testUser.getId(), byUsername.getId());

        Account byUsernameCached = redisAccountRepo.getByUsername(testUser.getUsername());
        assertNotNull(byUsernameCached);
        assertEquals(testUser.getId(), byUsernameCached.getId());
    }

    @Test
    @DisplayName("Account: Update invalidates and re-caches")
    public void testAccountUpdate() {
        redisAccountRepo.create(testUser);

        testUser.setUsername("updated_user_" + System.currentTimeMillis());
        boolean updated = redisAccountRepo.update(testUser);
        assertTrue(updated);

        Account fromCache = redisAccountRepo.getById(testUser.getId());
        assertNotNull(fromCache);
        assertEquals(testUser.getUsername(), fromCache.getUsername());
    }

    @Test
    @DisplayName("Account: Delete removes from cache")
    public void testAccountDelete() {
        redisAccountRepo.create(testUser);
        ObjectId userId = testUser.getId();

        boolean deleted = redisAccountRepo.delete(userId);
        assertTrue(deleted);

        Account fromMongo = mongoAccountRepo.getById(userId);
        assertNull(fromMongo);
        testUser = null;
    }

    @Test
    @DisplayName("Board: Create and retrieve from cache")
    public void testBoardCreateAndCache() {
        redisBoardRepo.create(testBoard);
        assertNotNull(testBoard.getId());

        Board fromCache = redisBoardRepo.getById(testBoard.getId());
        assertNotNull(fromCache);
        assertEquals(testBoard.getName(), fromCache.getName());
    }

    @Test
    @DisplayName("Board: Cache miss falls back to MongoDB")
    public void testBoardCacheMissFallback() {
        mongoBoardRepo.create(testBoard);
        assertNotNull(testBoard.getId());

        Board fromRepo = redisBoardRepo.getById(testBoard.getId());
        assertNotNull(fromRepo);
        assertEquals(testBoard.getName(), fromRepo.getName());
    }

    @Test
    @DisplayName("Board: Update invalidates and re-caches")
    public void testBoardUpdate() {
        redisBoardRepo.create(testBoard);

        testBoard.setName("updated_board_" + System.currentTimeMillis());
        boolean updated = redisBoardRepo.update(testBoard);
        assertTrue(updated);

        Board fromCache = redisBoardRepo.getById(testBoard.getId());
        assertNotNull(fromCache);
        assertEquals(testBoard.getName(), fromCache.getName());
    }

    @Test
    @DisplayName("Board: Delete removes from cache")
    public void testBoardDelete() {
        redisBoardRepo.create(testBoard);
        ObjectId boardId = testBoard.getId();

        boolean deleted = redisBoardRepo.delete(boardId);
        assertTrue(deleted);

        Board fromMongo = mongoBoardRepo.getById(boardId);
        assertNull(fromMongo);
        testBoard = null;
    }

    @Test
    @DisplayName("Post: Create and retrieve from cache")
    public void testPostCreateAndCache() {
        redisPostRepo.create(testPost);
        assertNotNull(testPost.getId());

        Post fromCache = redisPostRepo.getById(testPost.getId());
        assertNotNull(fromCache);
        assertEquals(testPost.getContent(), fromCache.getContent());
    }

    @Test
    @DisplayName("Post: Cache miss falls back to MongoDB")
    public void testPostCacheMissFallback() {
        mongoPostRepo.create(testPost);
        assertNotNull(testPost.getId());

        Post fromRepo = redisPostRepo.getById(testPost.getId());
        assertNotNull(fromRepo);
        assertEquals(testPost.getContent(), fromRepo.getContent());
    }

    @Test
    @DisplayName("Post: Update invalidates and re-caches")
    public void testPostUpdate() {
        redisPostRepo.create(testPost);

        testPost.setContent("updated content " + System.currentTimeMillis());
        boolean updated = redisPostRepo.update(testPost);
        assertTrue(updated);

        Post fromCache = redisPostRepo.getById(testPost.getId());
        assertNotNull(fromCache);
        assertEquals(testPost.getContent(), fromCache.getContent());
    }

    @Test
    @DisplayName("Post: Delete removes from cache")
    public void testPostDelete() {
        redisPostRepo.create(testPost);
        ObjectId postId = testPost.getId();

        boolean deleted = redisPostRepo.delete(postId);
        assertTrue(deleted);

        Post fromMongo = mongoPostRepo.getById(postId);
        assertNull(fromMongo);
        testPost = null;
    }

    @Test
    @DisplayName("Post: Add comment invalidates cache")
    public void testPostAddCommentInvalidatesCache() {
        redisPostRepo.create(testPost);

        Post cachedBefore = redisPostRepo.getById(testPost.getId());
        int commentsBefore = cachedBefore.getComments().size();

        AccountSnapshot commenter = new AccountSnapshot(new ObjectId(), "commenter", "commenter@example.com");
        Comment comment = new Comment("Test comment", commenter);
        comment.setId(new ObjectId());
        comment.setCreatedAt(Instant.now());
        redisPostRepo.addComment(testPost.getId(), comment);

        Post cachedAfter = redisPostRepo.getById(testPost.getId());
        assertEquals(commentsBefore + 1, cachedAfter.getComments().size());
    }

    @Test
    @DisplayName("Redis health check")
    public void testRedisHealthCheck() {
        assertTrue(redisAccountRepo.isRedisAvailable());
    }

    @Test
    @DisplayName("Clear all cache")
    public void testClearAllCache() {
        redisAccountRepo.create(testUser);
        redisBoardRepo.create(testBoard);
        redisPostRepo.create(testPost);

        redisAccountRepo.clearAllCache();
    }
}
