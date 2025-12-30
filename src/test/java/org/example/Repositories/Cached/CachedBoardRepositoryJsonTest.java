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
class CachedBoardRepositoryJsonTest {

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

    // ============ getByIdAsJson Tests ============

    @Test
    void testGetByIdAsJson_CacheHit_ReturnsRawJson() {
        ObjectId boardId = new ObjectId();
        String cacheKey = CacheKeyBuilder.boardById(boardId);
        String cachedJson = "{\"name\":\"Test Board\",\"owner\":{\"username\":\"owner\"}}";

        when(redis.jsonGetRaw(cacheKey)).thenReturn(Optional.of(cachedJson));

        Optional<String> result = repository.getByIdAsJson(boardId);

        assertTrue(result.isPresent());
        assertEquals(cachedJson, result.get());
        verify(delegate, never()).getById(any());
    }

    @Test
    void testGetByIdAsJson_CacheMiss_FetchesCachesReturns() {
        Board board = createTestBoard();
        ObjectId boardId = new ObjectId();
        board.setId(boardId);
        String cacheKey = CacheKeyBuilder.boardById(boardId);
        String expectedJson = "{\"name\":\"Test Board\"}";

        when(redis.jsonGetRaw(cacheKey))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(expectedJson));
        when(delegate.getById(boardId)).thenReturn(board);

        Optional<String> result = repository.getByIdAsJson(boardId);

        assertTrue(result.isPresent());
        verify(delegate).getById(boardId);
        verify(redis).jsonSet(eq(cacheKey), eq(board));
    }

    @Test
    void testGetByIdAsJson_NotFound_ReturnsEmptyOptional() {
        ObjectId boardId = new ObjectId();
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(redis.jsonGetRaw(cacheKey)).thenReturn(Optional.empty());
        when(delegate.getById(boardId)).thenReturn(null);

        Optional<String> result = repository.getByIdAsJson(boardId);

        assertFalse(result.isPresent());
        verify(redis, never()).jsonSet(anyString(), any());
    }

    // ============ getAllAsJson Tests ============

    @Test
    void testGetAllAsJson_SerializesAndCachesEach() {
        Board board1 = createTestBoard();
        board1.setId(new ObjectId());
        Board board2 = createTestBoard();
        board2.setId(new ObjectId());
        board2.setName("Board 2");
        List<Board> boards = Arrays.asList(board1, board2);

        when(delegate.getAll()).thenReturn(boards);

        String result = repository.getAllAsJson();

        assertNotNull(result);
        assertFalse(result.isEmpty());
        assertNotEquals("[]", result);
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board1.getId())), eq(board1));
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board2.getId())), eq(board2));
    }

    @Test
    void testGetAllAsJson_EmptyList_ReturnsEmptyArray() {
        when(delegate.getAll()).thenReturn(Collections.emptyList());

        String result = repository.getAllAsJson();

        // JsonSerializer with polymorphic typing includes type info
        assertTrue(result.contains("[]"), "Result should represent an empty array");
    }

    // ============ getBoardsByMemberAsJson Tests ============

    @Test
    void testGetBoardsByMemberAsJson_SerializesAndCachesEach() {
        ObjectId accountId = new ObjectId();
        Board board1 = createTestBoard();
        board1.setId(new ObjectId());
        Board board2 = createTestBoard();
        board2.setId(new ObjectId());
        List<Board> boards = Arrays.asList(board1, board2);

        when(delegate.getBoardsByMember(accountId)).thenReturn(boards);

        String result = repository.getBoardsByMemberAsJson(accountId);

        assertNotNull(result);
        assertFalse(result.isEmpty());
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board1.getId())), eq(board1));
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board2.getId())), eq(board2));
    }

    @Test
    void testGetBoardsByMemberAsJson_EmptyList_ReturnsEmptyArray() {
        ObjectId accountId = new ObjectId();

        when(delegate.getBoardsByMember(accountId)).thenReturn(Collections.emptyList());

        String result = repository.getBoardsByMemberAsJson(accountId);

        // JsonSerializer with polymorphic typing includes type info
        assertTrue(result.contains("[]"), "Result should represent an empty array");
    }

    // ============ getBoardsByOwnerAsJson Tests ============

    @Test
    void testGetBoardsByOwnerAsJson_SerializesAndCachesEach() {
        ObjectId ownerId = new ObjectId();
        Board board1 = createTestBoard();
        board1.setId(new ObjectId());
        Board board2 = createTestBoard();
        board2.setId(new ObjectId());
        List<Board> boards = Arrays.asList(board1, board2);

        when(delegate.getBoardsByOwner(ownerId)).thenReturn(boards);

        String result = repository.getBoardsByOwnerAsJson(ownerId);

        assertNotNull(result);
        assertFalse(result.isEmpty());
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board1.getId())), eq(board1));
        verify(redis).jsonSet(eq(CacheKeyBuilder.boardById(board2.getId())), eq(board2));
    }

    @Test
    void testGetBoardsByOwnerAsJson_EmptyList_ReturnsEmptyArray() {
        ObjectId ownerId = new ObjectId();

        when(delegate.getBoardsByOwner(ownerId)).thenReturn(Collections.emptyList());

        String result = repository.getBoardsByOwnerAsJson(ownerId);

        // JsonSerializer with polymorphic typing includes type info
        assertTrue(result.contains("[]"), "Result should represent an empty array");
    }

    // ============ getPostsAsJson Tests ============

    @Test
    void testGetPostsAsJson_CacheHit_ReturnsPathJson() {
        ObjectId boardId = new ObjectId();
        String cacheKey = CacheKeyBuilder.boardById(boardId);
        String cachedJson = "[{\"content\":\"Post 1\"},{\"content\":\"Post 2\"}]";

        when(redis.jsonGetRaw(cacheKey, "$.posts")).thenReturn(Optional.of(cachedJson));

        Optional<String> result = repository.getPostsAsJson(boardId);

        assertTrue(result.isPresent());
        assertEquals(cachedJson, result.get());
        verify(delegate, never()).getById(any());
    }

    @Test
    void testGetPostsAsJson_CacheMiss_CachesBoardAndReturnsPath() {
        Board board = createTestBoard();
        ObjectId boardId = new ObjectId();
        board.setId(boardId);
        String cacheKey = CacheKeyBuilder.boardById(boardId);
        String expectedJson = "[{\"content\":\"Post 1\"}]";

        when(redis.jsonGetRaw(cacheKey, "$.posts"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(expectedJson));
        when(delegate.getById(boardId)).thenReturn(board);

        Optional<String> result = repository.getPostsAsJson(boardId);

        assertTrue(result.isPresent());
        verify(delegate).getById(boardId);
        verify(redis).jsonSet(eq(cacheKey), eq(board));
    }

    @Test
    void testGetPostsAsJson_BoardNotFound_ReturnsEmptyOptional() {
        ObjectId boardId = new ObjectId();
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(redis.jsonGetRaw(cacheKey, "$.posts")).thenReturn(Optional.empty());
        when(delegate.getById(boardId)).thenReturn(null);

        Optional<String> result = repository.getPostsAsJson(boardId);

        assertFalse(result.isPresent());
    }

    // ============ getMembersAsJson Tests ============

    @Test
    void testGetMembersAsJson_CacheHit_ReturnsPathJson() {
        ObjectId boardId = new ObjectId();
        String cacheKey = CacheKeyBuilder.boardById(boardId);
        String cachedJson = "[{\"account\":{\"username\":\"member1\"}},{\"account\":{\"username\":\"member2\"}}]";

        when(redis.jsonGetRaw(cacheKey, "$.members")).thenReturn(Optional.of(cachedJson));

        Optional<String> result = repository.getMembersAsJson(boardId);

        assertTrue(result.isPresent());
        assertEquals(cachedJson, result.get());
        verify(delegate, never()).getById(any());
    }

    @Test
    void testGetMembersAsJson_CacheMiss_CachesBoardAndReturnsPath() {
        Board board = createTestBoard();
        ObjectId boardId = new ObjectId();
        board.setId(boardId);
        String cacheKey = CacheKeyBuilder.boardById(boardId);
        String expectedJson = "[{\"account\":{\"username\":\"member1\"}}]";

        when(redis.jsonGetRaw(cacheKey, "$.members"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(expectedJson));
        when(delegate.getById(boardId)).thenReturn(board);

        Optional<String> result = repository.getMembersAsJson(boardId);

        assertTrue(result.isPresent());
        verify(delegate).getById(boardId);
        verify(redis).jsonSet(eq(cacheKey), eq(board));
    }

    @Test
    void testGetMembersAsJson_BoardNotFound_ReturnsEmptyOptional() {
        ObjectId boardId = new ObjectId();
        String cacheKey = CacheKeyBuilder.boardById(boardId);

        when(redis.jsonGetRaw(cacheKey, "$.members")).thenReturn(Optional.empty());
        when(delegate.getById(boardId)).thenReturn(null);

        Optional<String> result = repository.getMembersAsJson(boardId);

        assertFalse(result.isPresent());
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
}
