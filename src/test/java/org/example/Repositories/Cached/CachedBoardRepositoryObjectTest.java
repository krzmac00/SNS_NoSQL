package org.example.Repositories.Cached;

import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.RedisJsonOperations;
import org.example.Entities.*;
import org.example.Repositories.Interfaces.IBoardRepository;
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
class CachedBoardRepositoryObjectTest {

    @Mock
    private IBoardRepository delegate;

    @Mock
    private RedisJsonOperations redis;

    private CachedBoardRepository repository;

    private static final long TTL_SECONDS = 3600L;

    @BeforeEach
    void setUp() {
        repository = new CachedBoardRepository(delegate, redis, TTL_SECONDS);
        lenient().when(redis.isAvailable()).thenReturn(true);
    }

    // ============ create Tests ============

    @Test
    void testCreate_WithValidBoard_DelegatesToRepositoryAndCaches() {
        Board board = createTestBoard();
        board.setId(new ObjectId());
        String expectedKey = CacheKeyBuilder.boardById(board.getId());

        repository.create(board);

        verify(delegate).create(board);
        verify(redis).jsonSet(eq(expectedKey), eq(board), eq(TTL_SECONDS));
    }

    @Test
    void testCreate_WithNullId_DoesNotCache() {
        Board board = createTestBoard();
        board.setId(null);

        repository.create(board);

        verify(delegate).create(board);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    @Test
    void testCreate_InvalidatesOwnerBoardsCache() {
        Board board = createTestBoard();
        board.setId(new ObjectId());

        repository.create(board);

        verify(redis).jsonDel(CacheKeyBuilder.allBoards());
        verify(redis).jsonDel(CacheKeyBuilder.boardsByOwner(board.getOwner().getId()));
    }

    @Test
    void testCreate_WithRedisUnavailable_StillCreatesInDelegate() {
        Board board = createTestBoard();
        board.setId(new ObjectId());
        when(redis.isAvailable()).thenReturn(false);

        repository.create(board);

        verify(delegate).create(board);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ getById Tests ============

    @Test
    void testGetById_CacheHit_ReturnsCachedBoard() {
        Board board = createTestBoard();
        ObjectId boardId = new ObjectId();
        board.setId(boardId);
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(redis.jsonGet(cacheKey, Board.class)).thenReturn(Optional.of(board));

        Board result = repository.getById(boardId);

        assertNotNull(result);
        assertEquals(boardId, result.getId());
        assertEquals("Test Board", result.getName());
        verify(delegate, never()).getById(any());
    }

    @Test
    void testGetById_CacheMiss_FetchesFromDelegateAndCaches() {
        Board board = createTestBoard();
        ObjectId boardId = new ObjectId();
        board.setId(boardId);
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(redis.jsonGet(cacheKey, Board.class)).thenReturn(Optional.empty());
        when(delegate.getById(boardId)).thenReturn(board);

        Board result = repository.getById(boardId);

        assertNotNull(result);
        assertEquals(boardId, result.getId());
        verify(delegate).getById(boardId);
        verify(redis).jsonSet(eq(cacheKey), eq(board), eq(TTL_SECONDS));
    }

    @Test
    void testGetById_CacheMiss_BoardNotFound_ReturnsNull() {
        ObjectId boardId = new ObjectId();
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(redis.jsonGet(cacheKey, Board.class)).thenReturn(Optional.empty());
        when(delegate.getById(boardId)).thenReturn(null);

        Board result = repository.getById(boardId);

        assertNull(result);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ getAll Tests ============

    @Test
    void testGetAll_CachesEachBoard() {
        Board board1 = createTestBoard();
        board1.setId(new ObjectId());
        Board board2 = createTestBoard();
        board2.setId(new ObjectId());
        board2.setName("Board 2");
        List<Board> boards = Arrays.asList(board1, board2);

        when(delegate.getAll()).thenReturn(boards);

        List<Board> result = repository.getAll();

        assertEquals(2, result.size());
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board1.getId())), eq(board1), eq(TTL_SECONDS));
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board2.getId())), eq(board2), eq(TTL_SECONDS));
    }

    @Test
    void testGetAll_EmptyList_ReturnsEmptyList() {
        when(delegate.getAll()).thenReturn(Collections.emptyList());

        List<Board> result = repository.getAll();

        assertTrue(result.isEmpty());
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ update Tests ============

    @Test
    void testUpdate_Success_UpdatesCache() {
        Board board = createTestBoard();
        ObjectId boardId = new ObjectId();
        board.setId(boardId);
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(delegate.update(board)).thenReturn(true);

        boolean result = repository.update(board);

        assertTrue(result);
        verify(redis).jsonSet(eq(cacheKey), eq(board), eq(TTL_SECONDS));
    }

    @Test
    void testUpdate_Failure_DoesNotUpdateCache() {
        Board board = createTestBoard();
        board.setId(new ObjectId());

        when(delegate.update(board)).thenReturn(false);

        boolean result = repository.update(board);

        assertFalse(result);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ delete Tests ============

    @Test
    void testDelete_Success_InvalidatesAllRelatedCaches() {
        Board board = createTestBoardWithMembers();
        ObjectId boardId = board.getId();
        String idKey = CacheKeyBuilder.boardById(boardId);

        when(redis.jsonGet(idKey, Board.class)).thenReturn(Optional.of(board));
        when(delegate.delete(boardId)).thenReturn(true);

        boolean result = repository.delete(boardId);

        assertTrue(result);
        verify(redis).jsonDel(idKey);
        verify(redis).jsonDel(CacheKeyBuilder.boardsByOwner(board.getOwner().getId()));
        // Verify member caches invalidated
        for (BoardMember member : board.getMembers()) {
            verify(redis).jsonDel(CacheKeyBuilder.boardsByMember(member.getAccount().getId()));
        }
    }

    @Test
    void testDelete_Failure_DoesNotInvalidateCache() {
        ObjectId boardId = new ObjectId();
        String idKey = CacheKeyBuilder.boardById(boardId);

        when(redis.jsonGet(idKey, Board.class)).thenReturn(Optional.empty());
        when(delegate.getById(boardId)).thenReturn(null);
        when(delegate.delete(boardId)).thenReturn(false);

        boolean result = repository.delete(boardId);

        assertFalse(result);
    }

    // ============ addMember Tests ============

    @Test
    void testAddMember_Success_AppendsToMembersArray() {
        ObjectId boardId = new ObjectId();
        BoardMember member = createTestMember();
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(delegate.addMember(boardId, member)).thenReturn(true);
        when(redis.exists(cacheKey)).thenReturn(true);

        boolean result = repository.addMember(boardId, member);

        assertTrue(result);
        verify(redis).jsonArrAppend(eq(cacheKey), eq("$.members"), eq(member));
    }

    @Test
    void testAddMember_Success_InvalidatesMemberBoardsCache() {
        ObjectId boardId = new ObjectId();
        BoardMember member = createTestMember();

        when(delegate.addMember(boardId, member)).thenReturn(true);
        when(redis.exists(anyString())).thenReturn(false);

        boolean result = repository.addMember(boardId, member);

        assertTrue(result);
        verify(redis).jsonDel(CacheKeyBuilder.boardsByMember(member.getAccount().getId()));
    }

    @Test
    void testAddMember_CacheNotExists_NoArrayAppend() {
        ObjectId boardId = new ObjectId();
        BoardMember member = createTestMember();
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(delegate.addMember(boardId, member)).thenReturn(true);
        when(redis.exists(cacheKey)).thenReturn(false);

        boolean result = repository.addMember(boardId, member);

        assertTrue(result);
        verify(redis, never()).jsonArrAppend(anyString(), anyString(), any());
    }

    @Test
    void testAddMember_Failure_DoesNotModifyCache() {
        ObjectId boardId = new ObjectId();
        BoardMember member = createTestMember();

        when(delegate.addMember(boardId, member)).thenReturn(false);

        boolean result = repository.addMember(boardId, member);

        assertFalse(result);
        verify(redis, never()).jsonArrAppend(anyString(), anyString(), any());
        verify(redis, never()).jsonDel(anyString());
    }

    // ============ removeMember Tests ============

    @Test
    void testRemoveMember_Success_RefreshesCacheAndInvalidatesMemberBoards() {
        ObjectId boardId = new ObjectId();
        ObjectId accountId = new ObjectId();
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(delegate.removeMember(boardId, accountId)).thenReturn(true);

        boolean result = repository.removeMember(boardId, accountId);

        assertTrue(result);
        verify(redis).jsonDel(cacheKey);
        verify(redis).jsonDel(CacheKeyBuilder.boardsByMember(accountId));
    }

    @Test
    void testRemoveMember_Failure_DoesNotModifyCache() {
        ObjectId boardId = new ObjectId();
        ObjectId accountId = new ObjectId();

        when(delegate.removeMember(boardId, accountId)).thenReturn(false);

        boolean result = repository.removeMember(boardId, accountId);

        assertFalse(result);
        verify(redis, never()).jsonDel(anyString());
    }

    // ============ addPost Tests ============

    @Test
    void testAddPost_Success_AppendsToPostsArray() {
        ObjectId boardId = new ObjectId();
        Post post = createTestPost();
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(delegate.addPost(boardId, post)).thenReturn(true);
        when(redis.exists(cacheKey)).thenReturn(true);

        boolean result = repository.addPost(boardId, post);

        assertTrue(result);
        verify(redis).jsonArrAppend(eq(cacheKey), eq("$.posts"), eq(post));
    }

    @Test
    void testAddPost_CacheNotExists_NoArrayAppend() {
        ObjectId boardId = new ObjectId();
        Post post = createTestPost();
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(delegate.addPost(boardId, post)).thenReturn(true);
        when(redis.exists(cacheKey)).thenReturn(false);

        boolean result = repository.addPost(boardId, post);

        assertTrue(result);
        verify(redis, never()).jsonArrAppend(anyString(), anyString(), any());
    }

    // ============ removePost Tests ============

    @Test
    void testRemovePost_Success_RefreshesCache() {
        ObjectId boardId = new ObjectId();
        ObjectId postId = new ObjectId();
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(delegate.removePost(boardId, postId)).thenReturn(true);

        boolean result = repository.removePost(boardId, postId);

        assertTrue(result);
        verify(redis).jsonDel(cacheKey);
    }

    // ============ getBoardsByMember Tests ============

    @Test
    void testGetBoardsByMember_CachesEachBoard() {
        ObjectId accountId = new ObjectId();
        Board board1 = createTestBoard();
        board1.setId(new ObjectId());
        Board board2 = createTestBoard();
        board2.setId(new ObjectId());
        List<Board> boards = Arrays.asList(board1, board2);

        when(delegate.getBoardsByMember(accountId)).thenReturn(boards);

        List<Board> result = repository.getBoardsByMember(accountId);

        assertEquals(2, result.size());
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board1.getId())), eq(board1), eq(TTL_SECONDS));
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board2.getId())), eq(board2), eq(TTL_SECONDS));
    }

    // ============ getBoardsByOwner Tests ============

    @Test
    void testGetBoardsByOwner_CachesEachBoard() {
        ObjectId ownerId = new ObjectId();
        Board board1 = createTestBoard();
        board1.setId(new ObjectId());
        Board board2 = createTestBoard();
        board2.setId(new ObjectId());
        List<Board> boards = Arrays.asList(board1, board2);

        when(delegate.getBoardsByOwner(ownerId)).thenReturn(boards);

        List<Board> result = repository.getBoardsByOwner(ownerId);

        assertEquals(2, result.size());
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board1.getId())), eq(board1), eq(TTL_SECONDS));
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board2.getId())), eq(board2), eq(TTL_SECONDS));
    }

    // ============ Helper Methods ============

    private Board createTestBoard() {
        User owner = new User("owner", "owner@example.com", "password123");
        owner.setId(new ObjectId());
        AccountSnapshot ownerSnapshot = AccountSnapshot.fromAccount(owner);
        Board board = new Board("Test Board", ownerSnapshot);
        board.setCreatedAt(Instant.now());
        return board;
    }

    private Board createTestBoardWithMembers() {
        Board board = createTestBoard();
        board.setId(new ObjectId());

        User member1 = new User("member1", "member1@example.com", "pass123");
        member1.setId(new ObjectId());
        User member2 = new User("member2", "member2@example.com", "pass123");
        member2.setId(new ObjectId());

        board.addMember(BoardMember.fromAccount(member1, Instant.now()));
        board.addMember(BoardMember.fromAccount(member2, Instant.now()));

        return board;
    }

    private BoardMember createTestMember() {
        User user = new User("member", "member@example.com", "password123");
        user.setId(new ObjectId());
        return BoardMember.fromAccount(user, Instant.now());
    }

    private Post createTestPost() {
        User creator = new User("creator", "creator@example.com", "password123");
        creator.setId(new ObjectId());
        Board board = createTestBoard();
        board.setId(new ObjectId());

        Post post = new Post("Test content", AccountSnapshot.fromAccount(creator), BoardSnapshot.fromBoard(board));
        post.setId(new ObjectId());
        post.setCreatedAt(Instant.now());
        return post;
    }
}
