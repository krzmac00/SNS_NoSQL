package org.example.Repositories.Cached;

import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.RedisJsonOperations;
import org.example.Entities.*;
import org.example.Repositories.Interfaces.IAccountRepository;
import org.example.Repositories.Interfaces.IBoardRepository;
import org.example.Repositories.Interfaces.IPostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CachedPostRepositoryJsonTest {

    @Mock
    private IPostRepository delegate;

    @Mock
    private RedisJsonOperations redis;

    @Mock
    private IBoardRepository boardRepository;

    @Mock
    private IAccountRepository accountRepository;

    private CachedPostRepository repository;

    private static final long TTL_SECONDS = 1800L;

    @BeforeEach
    void setUp() {
        repository = new CachedPostRepository(delegate, redis, TTL_SECONDS);
        repository.setBoardRepository(boardRepository);
        repository.setAccountRepository(accountRepository);
        lenient().when(redis.isAvailable()).thenReturn(true);
    }

    // ============ getByIdAsJson Tests ============

    @Test
    void testGetByIdAsJson_CacheHit_ReturnsRawJson() {
        ObjectId postId = new ObjectId();
        String cacheKey = CacheKeyBuilder.postById(postId);
        String cachedJson = "{\"content\":\"Test content\",\"creator\":{\"username\":\"creator\"}}";

        when(redis.jsonGetRaw(cacheKey)).thenReturn(Optional.of(cachedJson));

        Optional<String> result = repository.getByIdAsJson(postId);

        assertTrue(result.isPresent());
        assertEquals(cachedJson, result.get());
        verify(delegate, never()).getById(any());
    }

    @Test
    void testGetByIdAsJson_CacheMiss_FetchesCachesReturns() {
        Post post = createTestPost();
        ObjectId postId = new ObjectId();
        post.setId(postId);
        String cacheKey = CacheKeyBuilder.postById(postId);
        String expectedJson = "{\"content\":\"Test content\"}";

        when(redis.jsonGetRaw(cacheKey))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(expectedJson));
        when(delegate.getById(postId)).thenReturn(post);

        Optional<String> result = repository.getByIdAsJson(postId);

        assertTrue(result.isPresent());
        verify(delegate).getById(postId);
        verify(redis).jsonSet(eq(cacheKey), eq(post));
    }

    @Test
    void testGetByIdAsJson_NotFound_ReturnsEmptyOptional() {
        ObjectId postId = new ObjectId();
        String cacheKey = CacheKeyBuilder.postById(postId);

        when(redis.jsonGetRaw(cacheKey)).thenReturn(Optional.empty());
        when(delegate.getById(postId)).thenReturn(null);

        Optional<String> result = repository.getByIdAsJson(postId);

        assertFalse(result.isPresent());
        verify(redis, never()).jsonSet(anyString(), any());
    }

    // ============ getAllAsJson Tests ============

    @Test
    void testGetAllAsJson_SerializesAndCachesEach() {
        Post post1 = createTestPost();
        post1.setId(new ObjectId());
        Post post2 = createTestPost();
        post2.setId(new ObjectId());
        post2.setContent("Post 2");
        List<Post> posts = Arrays.asList(post1, post2);

        when(delegate.getAll()).thenReturn(posts);

        String result = repository.getAllAsJson();

        assertNotNull(result);
        assertFalse(result.isEmpty());
        assertNotEquals("[]", result);
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post1.getId())), eq(post1));
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post2.getId())), eq(post2));
    }

    @Test
    void testGetAllAsJson_EmptyList_ReturnsEmptyArray() {
        when(delegate.getAll()).thenReturn(Collections.emptyList());

        String result = repository.getAllAsJson();

        // JsonSerializer with polymorphic typing includes type info
        assertTrue(result.contains("[]"), "Result should represent an empty array");
    }

    // ============ getByBoardAsJson Tests ============

    @Test
    void testGetByBoardAsJson_BoardRepositoryNotSet_ReturnsEmptyArray() {
        CachedPostRepository repoWithoutBoardRepo = new CachedPostRepository(delegate, redis, TTL_SECONDS);
        ObjectId boardId = new ObjectId();

        String result = repoWithoutBoardRepo.getByBoardAsJson(boardId);

        assertEquals("[]", result);
        verify(boardRepository, never()).getById(any());
    }

    @Test
    void testGetByBoardAsJson_BoardNotFound_ReturnsEmptyArray() {
        ObjectId boardId = new ObjectId();

        when(boardRepository.getById(boardId)).thenReturn(null);

        String result = repository.getByBoardAsJson(boardId);

        assertEquals("[]", result);
    }

    @Test
    void testGetByBoardAsJson_Success_SerializesAndCachesEach() {
        Board board = createTestBoard();
        ObjectId boardId = board.getId();
        Post post1 = createTestPost();
        post1.setId(new ObjectId());
        Post post2 = createTestPost();
        post2.setId(new ObjectId());
        List<Post> posts = Arrays.asList(post1, post2);

        when(boardRepository.getById(boardId)).thenReturn(board);
        when(delegate.getByBoard(board)).thenReturn(posts);

        String result = repository.getByBoardAsJson(boardId);

        assertNotNull(result);
        assertFalse(result.isEmpty());
        assertNotEquals("[]", result);
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post1.getId())), eq(post1));
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post2.getId())), eq(post2));
    }

    @Test
    void testGetByBoardAsJson_EmptyPosts_ReturnsEmptyArray() {
        Board board = createTestBoard();
        ObjectId boardId = board.getId();

        when(boardRepository.getById(boardId)).thenReturn(board);
        when(delegate.getByBoard(board)).thenReturn(Collections.emptyList());

        String result = repository.getByBoardAsJson(boardId);

        // JsonSerializer with polymorphic typing includes type info
        assertTrue(result.contains("[]"), "Result should represent an empty array");
    }

    // ============ getByCreatorAsJson Tests ============

    @Test
    void testGetByCreatorAsJson_AccountRepositoryNotSet_ReturnsEmptyArray() {
        CachedPostRepository repoWithoutAccountRepo = new CachedPostRepository(delegate, redis, TTL_SECONDS);
        ObjectId creatorId = new ObjectId();

        String result = repoWithoutAccountRepo.getByCreatorAsJson(creatorId);

        assertEquals("[]", result);
        verify(accountRepository, never()).getById(any());
    }

    @Test
    void testGetByCreatorAsJson_CreatorNotFound_ReturnsEmptyArray() {
        ObjectId creatorId = new ObjectId();

        when(accountRepository.getById(creatorId)).thenReturn(null);

        String result = repository.getByCreatorAsJson(creatorId);

        assertEquals("[]", result);
    }

    @Test
    void testGetByCreatorAsJson_Success_SerializesAndCachesEach() {
        Account creator = createTestAccount();
        ObjectId creatorId = creator.getId();
        Post post1 = createTestPost();
        post1.setId(new ObjectId());
        Post post2 = createTestPost();
        post2.setId(new ObjectId());
        List<Post> posts = Arrays.asList(post1, post2);

        when(accountRepository.getById(creatorId)).thenReturn(creator);
        when(delegate.getByCreator(creator)).thenReturn(posts);

        String result = repository.getByCreatorAsJson(creatorId);

        assertNotNull(result);
        assertFalse(result.isEmpty());
        assertNotEquals("[]", result);
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post1.getId())), eq(post1));
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post2.getId())), eq(post2));
    }

    @Test
    void testGetByCreatorAsJson_EmptyPosts_ReturnsEmptyArray() {
        Account creator = createTestAccount();
        ObjectId creatorId = creator.getId();

        when(accountRepository.getById(creatorId)).thenReturn(creator);
        when(delegate.getByCreator(creator)).thenReturn(Collections.emptyList());

        String result = repository.getByCreatorAsJson(creatorId);

        // JsonSerializer with polymorphic typing includes type info
        assertTrue(result.contains("[]"), "Result should represent an empty array");
    }

    // ============ getCommentsAsJson Tests ============

    @Test
    void testGetCommentsAsJson_CacheHit_ReturnsPathJson() {
        ObjectId postId = new ObjectId();
        String cacheKey = CacheKeyBuilder.postById(postId);
        String cachedJson = "[{\"content\":\"Comment 1\"},{\"content\":\"Comment 2\"}]";

        when(redis.jsonGetRaw(cacheKey, "$.comments")).thenReturn(Optional.of(cachedJson));

        Optional<String> result = repository.getCommentsAsJson(postId);

        assertTrue(result.isPresent());
        assertEquals(cachedJson, result.get());
        verify(delegate, never()).getById(any());
    }

    @Test
    void testGetCommentsAsJson_CacheMiss_CachesPostAndReturnsPath() {
        Post post = createTestPost();
        ObjectId postId = new ObjectId();
        post.setId(postId);
        String cacheKey = CacheKeyBuilder.postById(postId);
        String expectedJson = "[{\"content\":\"Comment 1\"}]";

        when(redis.jsonGetRaw(cacheKey, "$.comments"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(expectedJson));
        when(delegate.getById(postId)).thenReturn(post);

        Optional<String> result = repository.getCommentsAsJson(postId);

        assertTrue(result.isPresent());
        verify(delegate).getById(postId);
        verify(redis).jsonSet(eq(cacheKey), eq(post));
    }

    @Test
    void testGetCommentsAsJson_PostNotFound_ReturnsEmptyOptional() {
        ObjectId postId = new ObjectId();
        String cacheKey = CacheKeyBuilder.postById(postId);

        when(redis.jsonGetRaw(cacheKey, "$.comments")).thenReturn(Optional.empty());
        when(delegate.getById(postId)).thenReturn(null);

        Optional<String> result = repository.getCommentsAsJson(postId);

        assertFalse(result.isPresent());
    }

    // ============ Helper Methods ============

    private Post createTestPost() {
        User creator = new User("creator", "creator@example.com", "password123");
        creator.setId(new ObjectId());
        AccountSnapshot creatorSnapshot = AccountSnapshot.fromAccount(creator);

        User owner = new User("owner", "owner@example.com", "password123");
        owner.setId(new ObjectId());
        Board board = new Board("Test Board", AccountSnapshot.fromAccount(owner));
        board.setId(new ObjectId());
        BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(board);

        Post post = new Post("Test content", creatorSnapshot, boardSnapshot);
        post.setCreatedAt(Instant.now());
        return post;
    }

    private Board createTestBoard() {
        User owner = new User("owner", "owner@example.com", "password123");
        owner.setId(new ObjectId());
        AccountSnapshot ownerSnapshot = AccountSnapshot.fromAccount(owner);
        Board board = new Board("Test Board", ownerSnapshot);
        board.setId(new ObjectId());
        board.setCreatedAt(Instant.now());
        return board;
    }

    private Account createTestAccount() {
        User user = new User("testuser", "test@example.com", "password123");
        user.setId(new ObjectId());
        return user;
    }
}
