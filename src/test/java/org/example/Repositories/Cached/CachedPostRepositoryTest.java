package org.example.Repositories.Cached;

import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.RedisSerializer;
import org.example.Config.RedisConnectionManager;
import org.example.Entities.*;
import org.example.Repositories.MongoPostRepository;
import org.junit.jupiter.api.*;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import redis.clients.jedis.Jedis;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CachedPostRepositoryTest {

    @Mock
    private MongoPostRepository mongoRepo;

    @Mock
    private RedisConnectionManager redisManager;

    @Mock
    private Jedis jedis;

    private CachedPostRepository cachedRepo;
    private RedisSerializer serializer;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        when(redisManager.getConnection()).thenReturn(jedis);
        when(redisManager.getConnection(anyBoolean())).thenReturn(jedis);
        cachedRepo = new CachedPostRepository(mongoRepo, redisManager);
        serializer = new RedisSerializer();
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    private Post createTestPost() {
        AccountSnapshot creator = new AccountSnapshot(new ObjectId(), "testuser", "test@example.com");
        AccountSnapshot boardOwner = new AccountSnapshot(new ObjectId(), "owner", "owner@example.com");
        BoardSnapshot board = new BoardSnapshot(new ObjectId(), "Test Board", boardOwner);

        Post post = new Post("Test post content", creator, board);
        post.setId(new ObjectId());
        post.setCreatedAt(Instant.now());
        post.setVersion(0);
        return post;
    }

    private Comment createTestComment() {
        AccountSnapshot creator = new AccountSnapshot(new ObjectId(), "commenter", "commenter@example.com");
        Comment comment = new Comment("Test comment", creator);
        comment.setCreatedAt(Instant.now());
        return comment;
    }

    private Board createTestBoard() {
        AccountSnapshot owner = new AccountSnapshot(new ObjectId(), "owner", "owner@example.com");
        Board board = new Board("Test Board", owner);
        board.setId(new ObjectId());
        board.setCreatedAt(Instant.now());
        return board;
    }

    private Account createTestAccount() {
        User user = new User("testuser", "test@example.com", "password123");
        user.setId(new ObjectId());
        user.setCreatedAt(Instant.now());
        return user;
    }

    @Test
    @DisplayName("addComment should invalidate post cache")
    void testAddComment_InvalidatesPostCache() {
        // Arrange
        Post post = createTestPost();
        Comment comment = createTestComment();
        when(mongoRepo.addComment(post.getId(), comment)).thenReturn(true);

        // Act
        boolean result = cachedRepo.addComment(post.getId(), comment);

        // Assert
        assertTrue(result);

        // Verify post cache was invalidated
        verify(jedis).del(CacheKeyBuilder.postById(post.getId()));
    }

    @Test
    @DisplayName("updateComment should invalidate post cache")
    void testUpdateComment_InvalidatesPostCache() {
        // Arrange
        Post post = createTestPost();
        ObjectId commentId = new ObjectId();
        String newContent = "Updated comment content";

        when(mongoRepo.updateComment(post.getId(), commentId, newContent)).thenReturn(true);

        // Act
        boolean result = cachedRepo.updateComment(post.getId(), commentId, newContent);

        // Assert
        assertTrue(result);

        // Verify post cache was invalidated
        verify(jedis).del(CacheKeyBuilder.postById(post.getId()));
    }

    @Test
    @DisplayName("deleteComment should invalidate post cache")
    void testDeleteComment_InvalidatesPostCache() {
        // Arrange
        Post post = createTestPost();
        ObjectId commentId = new ObjectId();

        when(mongoRepo.deleteComment(post.getId(), commentId)).thenReturn(true);

        // Act
        boolean result = cachedRepo.deleteComment(post.getId(), commentId);

        // Assert
        assertTrue(result);

        // Verify post cache was invalidated
        verify(jedis).del(CacheKeyBuilder.postById(post.getId()));
    }

    @Test
    @DisplayName("getByBoard should cache post ID list")
    void testGetByBoard_CachesPostIdList() {
        // Arrange
        Board board = createTestBoard();
        Post post1 = createTestPost();
        Post post2 = createTestPost();
        List<Post> posts = Arrays.asList(post1, post2);

        String queryKey = CacheKeyBuilder.postsByBoard(board.getId());
        when(jedis.get(queryKey)).thenReturn(null);
        when(mongoRepo.getByBoard(board)).thenReturn(posts);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act
        List<Post> result = cachedRepo.getByBoard(board);

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());

        // Verify MongoDB was called
        verify(mongoRepo, times(1)).getByBoard(board);

        // Verify query result (ID list) was cached
        verify(jedis).setex(eq(queryKey), anyLong(), anyString());

        // Verify individual posts were cached
        verify(jedis).setex(eq(CacheKeyBuilder.postById(post1.getId())), anyLong(), anyString());
        verify(jedis).setex(eq(CacheKeyBuilder.postById(post2.getId())), anyLong(), anyString());
    }

    @Test
    @DisplayName("getById should return cached post on cache hit")
    void testGetById_CacheHit() {
        // Arrange
        Post post = createTestPost();
        String cacheKey = CacheKeyBuilder.postById(post.getId());
        String cachedJson = serializer.serialize(post);

        when(jedis.get(cacheKey)).thenReturn(cachedJson);

        // Act
        Post result = cachedRepo.getById(post.getId());

        // Assert
        assertNotNull(result);
        assertEquals(post.getId(), result.getId());
        assertEquals(post.getContent(), result.getContent());

        // Verify MongoDB was not called
        verify(mongoRepo, never()).getById(any(ObjectId.class));
    }

    @Test
    @DisplayName("create should cache post and invalidate query caches")
    void testCreate_CachesPostAndInvalidatesQueries() {
        // Arrange
        Post post = createTestPost();
        doNothing().when(mongoRepo).create(post);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act
        cachedRepo.create(post);

        // Assert
        verify(mongoRepo, times(1)).create(post);

        // Verify post was cached
        verify(jedis).setex(eq(CacheKeyBuilder.postById(post.getId())), anyLong(), anyString());

        // Verify query caches were invalidated
        verify(jedis).del(CacheKeyBuilder.postsByBoard(post.getBoard().getId()));
        verify(jedis).del(CacheKeyBuilder.postsByCreator(post.getCreator().getId()));
    }

    @Test
    @DisplayName("delete should invalidate post and query caches")
    void testDelete_InvalidatesAllCaches() {
        // Arrange
        Post post = createTestPost();
        when(mongoRepo.getById(post.getId())).thenReturn(post);
        when(mongoRepo.delete(post.getId())).thenReturn(true);

        // Act
        boolean result = cachedRepo.delete(post.getId());

        // Assert
        assertTrue(result);

        // Verify post cache was invalidated
        verify(jedis).del(CacheKeyBuilder.postById(post.getId()));

        // Verify query caches were invalidated
        verify(jedis).del(CacheKeyBuilder.postsByBoard(post.getBoard().getId()));
        verify(jedis).del(CacheKeyBuilder.postsByCreator(post.getCreator().getId()));
    }

    @Test
    @DisplayName("update should only invalidate post cache")
    void testUpdate_InvalidatesOnlyPostCache() {
        // Arrange
        Post post = createTestPost();
        when(mongoRepo.update(post)).thenReturn(true);

        // Act
        boolean result = cachedRepo.update(post);

        // Assert
        assertTrue(result);

        // Verify only post cache was invalidated
        verify(jedis).del(CacheKeyBuilder.postById(post.getId()));

        // Verify query caches were NOT invalidated by checking no del calls with board/creator keys
        // We verify that only 1 del call was made (for post ID)
        verify(jedis, times(1)).del(anyString());
    }

    @Test
    @DisplayName("Post with comments should be cached with comments")
    void testCachePostWithComments() {
        // Arrange
        Post post = createTestPost();
        Comment comment1 = createTestComment();
        Comment comment2 = createTestComment();
        post.addComment(comment1);
        post.addComment(comment2);

        String cacheKey = CacheKeyBuilder.postById(post.getId());
        when(jedis.get(cacheKey)).thenReturn(null);
        when(mongoRepo.getById(post.getId())).thenReturn(post);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act - first call misses cache
        Post result = cachedRepo.getById(post.getId());

        // Assert
        assertNotNull(result);
        assertEquals(2, result.getComments().size());

        // Verify MongoDB was called
        verify(mongoRepo, times(1)).getById(post.getId());

        // Verify post (with comments) was cached
        verify(jedis).setex(eq(cacheKey), anyLong(), argThat(json ->
                json.contains("comments") && json.contains(comment1.getContent())
        ));
    }
}
