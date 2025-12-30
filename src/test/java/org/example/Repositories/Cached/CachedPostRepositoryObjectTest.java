package org.example.Repositories.Cached;

import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.RedisJsonOperations;
import org.example.Entities.*;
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
class CachedPostRepositoryObjectTest {

    @Mock
    private IPostRepository delegate;

    @Mock
    private RedisJsonOperations redis;

    private CachedPostRepository repository;

    private static final long TTL_SECONDS = 1800L;

    @BeforeEach
    void setUp() {
        repository = new CachedPostRepository(delegate, redis, TTL_SECONDS);
        lenient().when(redis.isAvailable()).thenReturn(true);
    }

    // ============ create Tests ============

    @Test
    void testCreate_WithValidPost_DelegatesToRepositoryAndCaches() {
        Post post = createTestPost();
        post.setId(new ObjectId());
        String expectedKey = CacheKeyBuilder.postById(post.getId());

        repository.create(post);

        verify(delegate).create(post);
        verify(redis).jsonSet(eq(expectedKey), eq(post), eq(TTL_SECONDS));
    }

    @Test
    void testCreate_WithNullId_DoesNotCache() {
        Post post = createTestPost();
        post.setId(null);

        repository.create(post);

        verify(delegate).create(post);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    @Test
    void testCreate_InvalidatesListCaches() {
        Post post = createTestPost();
        post.setId(new ObjectId());

        repository.create(post);

        verify(redis).jsonDel(CacheKeyBuilder.allPosts());
        verify(redis).jsonDel(CacheKeyBuilder.postsByBoard(post.getBoard().getId()));
        verify(redis).jsonDel(CacheKeyBuilder.postsByCreator(post.getCreator().getId()));
    }

    @Test
    void testCreate_WithRedisUnavailable_StillCreatesInDelegate() {
        Post post = createTestPost();
        post.setId(new ObjectId());
        when(redis.isAvailable()).thenReturn(false);

        repository.create(post);

        verify(delegate).create(post);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ getById Tests ============

    @Test
    void testGetById_CacheHit_ReturnsCachedPost() {
        Post post = createTestPost();
        ObjectId postId = new ObjectId();
        post.setId(postId);
        String cacheKey = CacheKeyBuilder.postById(postId);

        when(redis.jsonGet(cacheKey, Post.class)).thenReturn(Optional.of(post));

        Post result = repository.getById(postId);

        assertNotNull(result);
        assertEquals(postId, result.getId());
        assertEquals("Test content", result.getContent());
        verify(delegate, never()).getById(any());
    }

    @Test
    void testGetById_CacheMiss_FetchesFromDelegateAndCaches() {
        Post post = createTestPost();
        ObjectId postId = new ObjectId();
        post.setId(postId);
        String cacheKey = CacheKeyBuilder.postById(postId);

        when(redis.jsonGet(cacheKey, Post.class)).thenReturn(Optional.empty());
        when(delegate.getById(postId)).thenReturn(post);

        Post result = repository.getById(postId);

        assertNotNull(result);
        assertEquals(postId, result.getId());
        verify(delegate).getById(postId);
        verify(redis).jsonSet(eq(cacheKey), eq(post), eq(TTL_SECONDS));
    }

    @Test
    void testGetById_CacheMiss_PostNotFound_ReturnsNull() {
        ObjectId postId = new ObjectId();
        String cacheKey = CacheKeyBuilder.postById(postId);

        when(redis.jsonGet(cacheKey, Post.class)).thenReturn(Optional.empty());
        when(delegate.getById(postId)).thenReturn(null);

        Post result = repository.getById(postId);

        assertNull(result);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ getAll Tests ============

    @Test
    void testGetAll_CachesEachPost() {
        Post post1 = createTestPost();
        post1.setId(new ObjectId());
        Post post2 = createTestPost();
        post2.setId(new ObjectId());
        post2.setContent("Post 2");
        List<Post> posts = Arrays.asList(post1, post2);

        when(delegate.getAll()).thenReturn(posts);

        List<Post> result = repository.getAll();

        assertEquals(2, result.size());
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post1.getId())), eq(post1), eq(TTL_SECONDS));
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post2.getId())), eq(post2), eq(TTL_SECONDS));
    }

    @Test
    void testGetAll_EmptyList_ReturnsEmptyList() {
        when(delegate.getAll()).thenReturn(Collections.emptyList());

        List<Post> result = repository.getAll();

        assertTrue(result.isEmpty());
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ update Tests ============

    @Test
    void testUpdate_Success_UpdatesCache() {
        Post post = createTestPost();
        ObjectId postId = new ObjectId();
        post.setId(postId);
        String cacheKey = CacheKeyBuilder.postById(postId);

        when(delegate.update(post)).thenReturn(true);

        boolean result = repository.update(post);

        assertTrue(result);
        verify(redis).jsonSet(eq(cacheKey), eq(post), eq(TTL_SECONDS));
    }

    @Test
    void testUpdate_Failure_DoesNotUpdateCache() {
        Post post = createTestPost();
        post.setId(new ObjectId());

        when(delegate.update(post)).thenReturn(false);

        boolean result = repository.update(post);

        assertFalse(result);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ delete Tests ============

    @Test
    void testDelete_Success_InvalidatesAllRelatedCaches() {
        Post post = createTestPost();
        ObjectId postId = new ObjectId();
        post.setId(postId);
        String idKey = CacheKeyBuilder.postById(postId);

        when(redis.jsonGet(idKey, Post.class)).thenReturn(Optional.of(post));
        when(delegate.delete(postId)).thenReturn(true);

        boolean result = repository.delete(postId);

        assertTrue(result);
        verify(redis).jsonDel(idKey);
        verify(redis).jsonDel(CacheKeyBuilder.postsByBoard(post.getBoard().getId()));
        verify(redis).jsonDel(CacheKeyBuilder.postsByCreator(post.getCreator().getId()));
    }

    @Test
    void testDelete_Failure_DoesNotInvalidateCache() {
        ObjectId postId = new ObjectId();
        String idKey = CacheKeyBuilder.postById(postId);

        when(redis.jsonGet(idKey, Post.class)).thenReturn(Optional.empty());
        when(delegate.getById(postId)).thenReturn(null);
        when(delegate.delete(postId)).thenReturn(false);

        boolean result = repository.delete(postId);

        assertFalse(result);
    }

    // ============ getByBoard Tests ============

    @Test
    void testGetByBoard_CachesEachPost() {
        Board board = createTestBoard();
        Post post1 = createTestPost();
        post1.setId(new ObjectId());
        Post post2 = createTestPost();
        post2.setId(new ObjectId());
        List<Post> posts = Arrays.asList(post1, post2);

        when(delegate.getByBoard(board)).thenReturn(posts);

        List<Post> result = repository.getByBoard(board);

        assertEquals(2, result.size());
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post1.getId())), eq(post1), eq(TTL_SECONDS));
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post2.getId())), eq(post2), eq(TTL_SECONDS));
    }

    // ============ getByCreator Tests ============

    @Test
    void testGetByCreator_CachesEachPost() {
        Account creator = createTestAccount();
        Post post1 = createTestPost();
        post1.setId(new ObjectId());
        Post post2 = createTestPost();
        post2.setId(new ObjectId());
        List<Post> posts = Arrays.asList(post1, post2);

        when(delegate.getByCreator(creator)).thenReturn(posts);

        List<Post> result = repository.getByCreator(creator);

        assertEquals(2, result.size());
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post1.getId())), eq(post1), eq(TTL_SECONDS));
        verify(redis).jsonSet(eq(CacheKeyBuilder.postById(post2.getId())), eq(post2), eq(TTL_SECONDS));
    }

    // ============ addComment Tests ============

    @Test
    void testAddComment_Success_AppendsToCommentsArray() {
        ObjectId postId = new ObjectId();
        Comment comment = createTestComment();
        String cacheKey = CacheKeyBuilder.postById(postId);

        when(delegate.addComment(postId, comment)).thenReturn(true);
        when(redis.exists(cacheKey)).thenReturn(true);

        boolean result = repository.addComment(postId, comment);

        assertTrue(result);
        verify(redis).jsonArrAppend(eq(cacheKey), eq("$.comments"), eq(comment));
    }

    @Test
    void testAddComment_CacheNotExists_NoArrayAppend() {
        ObjectId postId = new ObjectId();
        Comment comment = createTestComment();
        String cacheKey = CacheKeyBuilder.postById(postId);

        when(delegate.addComment(postId, comment)).thenReturn(true);
        when(redis.exists(cacheKey)).thenReturn(false);

        boolean result = repository.addComment(postId, comment);

        assertTrue(result);
        verify(redis, never()).jsonArrAppend(anyString(), anyString(), any());
    }

    @Test
    void testAddComment_Failure_DoesNotModifyCache() {
        ObjectId postId = new ObjectId();
        Comment comment = createTestComment();

        when(delegate.addComment(postId, comment)).thenReturn(false);

        boolean result = repository.addComment(postId, comment);

        assertFalse(result);
        verify(redis, never()).jsonArrAppend(anyString(), anyString(), any());
    }

    // ============ updateComment Tests ============

    @Test
    void testUpdateComment_Success_RefreshesCache() {
        ObjectId postId = new ObjectId();
        ObjectId commentId = new ObjectId();
        String newContent = "Updated comment";
        String cacheKey = CacheKeyBuilder.postById(postId);

        when(delegate.updateComment(postId, commentId, newContent)).thenReturn(true);

        boolean result = repository.updateComment(postId, commentId, newContent);

        assertTrue(result);
        verify(redis).jsonDel(cacheKey);
    }

    @Test
    void testUpdateComment_Failure_DoesNotRefreshCache() {
        ObjectId postId = new ObjectId();
        ObjectId commentId = new ObjectId();
        String newContent = "Updated comment";

        when(delegate.updateComment(postId, commentId, newContent)).thenReturn(false);

        boolean result = repository.updateComment(postId, commentId, newContent);

        assertFalse(result);
        verify(redis, never()).jsonDel(anyString());
    }

    // ============ deleteComment Tests ============

    @Test
    void testDeleteComment_Success_RefreshesCache() {
        ObjectId postId = new ObjectId();
        ObjectId commentId = new ObjectId();
        String cacheKey = CacheKeyBuilder.postById(postId);

        when(delegate.deleteComment(postId, commentId)).thenReturn(true);

        boolean result = repository.deleteComment(postId, commentId);

        assertTrue(result);
        verify(redis).jsonDel(cacheKey);
    }

    @Test
    void testDeleteComment_Failure_DoesNotRefreshCache() {
        ObjectId postId = new ObjectId();
        ObjectId commentId = new ObjectId();

        when(delegate.deleteComment(postId, commentId)).thenReturn(false);

        boolean result = repository.deleteComment(postId, commentId);

        assertFalse(result);
        verify(redis, never()).jsonDel(anyString());
    }

    // ============ deleteByBoard Tests ============

    @Test
    void testDeleteByBoard_Success_InvalidatesAllPostCaches() {
        Board board = createTestBoard();
        Post post1 = createTestPost();
        post1.setId(new ObjectId());
        Post post2 = createTestPost();
        post2.setId(new ObjectId());
        List<Post> posts = Arrays.asList(post1, post2);

        when(delegate.getByBoard(board)).thenReturn(posts);
        when(delegate.deleteByBoard(board)).thenReturn(true);

        boolean result = repository.deleteByBoard(board);

        assertTrue(result);
        verify(redis).jsonDel(CacheKeyBuilder.postById(post1.getId()));
        verify(redis).jsonDel(CacheKeyBuilder.postById(post2.getId()));
    }

    @Test
    void testDeleteByBoard_Failure_DoesNotInvalidateCaches() {
        Board board = createTestBoard();

        when(delegate.getByBoard(board)).thenReturn(Collections.emptyList());
        when(delegate.deleteByBoard(board)).thenReturn(false);

        boolean result = repository.deleteByBoard(board);

        assertFalse(result);
    }

    // ============ deleteByCreator Tests ============

    @Test
    void testDeleteByCreator_Success_InvalidatesAllPostCaches() {
        Account creator = createTestAccount();
        Post post1 = createTestPost();
        post1.setId(new ObjectId());
        Post post2 = createTestPost();
        post2.setId(new ObjectId());
        List<Post> posts = Arrays.asList(post1, post2);

        when(delegate.getByCreator(creator)).thenReturn(posts);
        when(delegate.deleteByCreator(creator)).thenReturn(true);

        boolean result = repository.deleteByCreator(creator);

        assertTrue(result);
        verify(redis).jsonDel(CacheKeyBuilder.postById(post1.getId()));
        verify(redis).jsonDel(CacheKeyBuilder.postById(post2.getId()));
    }

    @Test
    void testDeleteByCreator_Failure_DoesNotInvalidateCaches() {
        Account creator = createTestAccount();

        when(delegate.getByCreator(creator)).thenReturn(Collections.emptyList());
        when(delegate.deleteByCreator(creator)).thenReturn(false);

        boolean result = repository.deleteByCreator(creator);

        assertFalse(result);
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

    private Comment createTestComment() {
        User creator = new User("commenter", "commenter@example.com", "password123");
        creator.setId(new ObjectId());
        Comment comment = new Comment("Test comment", AccountSnapshot.fromAccount(creator));
        comment.setCreatedAt(Instant.now());
        return comment;
    }
}
