package org.example.Repositories.Cached;

import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.RedisSerializer;
import org.example.Config.RedisConnectionManager;
import org.example.Entities.*;
import org.example.Repositories.MongoBoardRepository;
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

class CachedBoardRepositoryTest {

    @Mock
    private MongoBoardRepository mongoRepo;

    @Mock
    private RedisConnectionManager redisManager;

    @Mock
    private Jedis jedis;

    private CachedBoardRepository cachedRepo;
    private RedisSerializer serializer;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        when(redisManager.getConnection()).thenReturn(jedis);
        when(redisManager.getConnection(anyBoolean())).thenReturn(jedis);
        cachedRepo = new CachedBoardRepository(mongoRepo, redisManager);
        serializer = new RedisSerializer();
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    private Board createTestBoard() {
        AccountSnapshot owner = new AccountSnapshot(new ObjectId(), "owner", "owner@example.com");
        Board board = new Board("Test Board", owner);
        board.setId(new ObjectId());
        board.setCreatedAt(Instant.now());
        board.setVersion(0);
        return board;
    }

    private BoardMember createTestMember() {
        AccountSnapshot account = new AccountSnapshot(new ObjectId(), "member", "member@example.com");
        return new BoardMember(account, Instant.now());
    }

    @Test
    @DisplayName("getById should return cached board on cache hit")
    void testGetById_CacheHit() {
        // Arrange
        Board board = createTestBoard();
        String cacheKey = CacheKeyBuilder.boardById(board.getId());
        String cachedJson = serializer.serialize(board);

        when(jedis.get(cacheKey)).thenReturn(cachedJson);

        // Act
        Board result = cachedRepo.getById(board.getId());

        // Assert
        assertNotNull(result);
        assertEquals(board.getId(), result.getId());
        assertEquals(board.getName(), result.getName());

        // Verify MongoDB was not called
        verify(mongoRepo, never()).getById(any(ObjectId.class));
    }

    @Test
    @DisplayName("getById should query MongoDB on cache miss")
    void testGetById_CacheMiss() {
        // Arrange
        Board board = createTestBoard();
        String cacheKey = CacheKeyBuilder.boardById(board.getId());

        when(jedis.get(cacheKey)).thenReturn(null);
        when(mongoRepo.getById(board.getId())).thenReturn(board);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act
        Board result = cachedRepo.getById(board.getId());

        // Assert
        assertNotNull(result);
        assertEquals(board.getId(), result.getId());

        // Verify MongoDB was called
        verify(mongoRepo, times(1)).getById(board.getId());
    }

    @Test
    @DisplayName("Board should be cached without posts")
    void testCacheBoardWithoutPosts() {
        // Arrange
        Board board = createTestBoard();
        AccountSnapshot creator = new AccountSnapshot(new ObjectId(), "creator", "creator@example.com");
        BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(board);
        Post post = new Post("Test content", creator, boardSnapshot);
        post.setId(new ObjectId());
        board.addPost(post);

        String cacheKey = CacheKeyBuilder.boardById(board.getId());
        when(jedis.get(cacheKey)).thenReturn(null);
        when(mongoRepo.getById(board.getId())).thenReturn(board);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act
        cachedRepo.getById(board.getId());

        // Assert - verify cached board has empty posts list
        verify(jedis).setex(eq(cacheKey), anyLong(), argThat(json -> {
            // The cached version should have empty posts array
            Board cached = serializer.deserialize(json, Board.class);
            return cached.getPosts().isEmpty();
        }));
    }

    @Test
    @DisplayName("Board should be cached with members")
    void testCacheBoardWithMembers() {
        // Arrange
        Board board = createTestBoard();
        BoardMember member1 = createTestMember();
        BoardMember member2 = createTestMember();
        board.addMember(member1);
        board.addMember(member2);

        String cacheKey = CacheKeyBuilder.boardById(board.getId());
        when(jedis.get(cacheKey)).thenReturn(null);
        when(mongoRepo.getById(board.getId())).thenReturn(board);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act
        Board result = cachedRepo.getById(board.getId());

        // Assert - verify cached board has members
        verify(jedis).setex(eq(cacheKey), anyLong(), argThat(json -> {
            Board cached = serializer.deserialize(json, Board.class);
            return cached.getMembers().size() == 2;
        }));
    }

    @Test
    @DisplayName("addMember should invalidate board and member query caches")
    void testAddMember_InvalidatesCaches() {
        // Arrange
        Board board = createTestBoard();
        BoardMember member = createTestMember();

        when(mongoRepo.addMember(board.getId(), member)).thenReturn(true);

        // Act
        boolean result = cachedRepo.addMember(board.getId(), member);

        // Assert
        assertTrue(result);

        // Verify board cache was invalidated
        verify(jedis).del(CacheKeyBuilder.boardById(board.getId()));

        // Verify member query cache was invalidated
        verify(jedis).del(CacheKeyBuilder.boardsByMember(member.getAccount().getId()));
    }

    @Test
    @DisplayName("removeMember should invalidate board and member query caches")
    void testRemoveMember_InvalidatesCaches() {
        // Arrange
        Board board = createTestBoard();
        ObjectId accountId = new ObjectId();

        when(mongoRepo.removeMember(board.getId(), accountId)).thenReturn(true);

        // Act
        boolean result = cachedRepo.removeMember(board.getId(), accountId);

        // Assert
        assertTrue(result);

        // Verify board cache was invalidated
        verify(jedis).del(CacheKeyBuilder.boardById(board.getId()));

        // Verify member query cache was invalidated
        verify(jedis).del(CacheKeyBuilder.boardsByMember(accountId));
    }

    @Test
    @DisplayName("getBoardsByMember should cache board ID list")
    void testGetBoardsByMember_CachesBoardIdList() {
        // Arrange
        ObjectId accountId = new ObjectId();
        Board board1 = createTestBoard();
        Board board2 = createTestBoard();
        List<Board> boards = Arrays.asList(board1, board2);

        String queryKey = CacheKeyBuilder.boardsByMember(accountId);
        when(jedis.get(queryKey)).thenReturn(null);
        when(mongoRepo.getBoardsByMember(accountId)).thenReturn(boards);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act
        List<Board> result = cachedRepo.getBoardsByMember(accountId);

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());

        // Verify MongoDB was called
        verify(mongoRepo, times(1)).getBoardsByMember(accountId);

        // Verify query result was cached
        verify(jedis).setex(eq(queryKey), anyLong(), anyString());
    }

    @Test
    @DisplayName("create should cache board and invalidate owner query caches")
    void testCreate_CachesBoardAndInvalidatesQueries() {
        // Arrange
        Board board = createTestBoard();
        doNothing().when(mongoRepo).create(board);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act
        cachedRepo.create(board);

        // Assert
        verify(mongoRepo, times(1)).create(board);

        // Verify board was cached
        verify(jedis).setex(eq(CacheKeyBuilder.boardById(board.getId())), anyLong(), anyString());

        // Verify owner query caches were invalidated
        verify(jedis).del(CacheKeyBuilder.boardsByOwner(board.getOwner().getId()));
        verify(jedis).del(CacheKeyBuilder.boardsByMember(board.getOwner().getId()));
    }

    @Test
    @DisplayName("delete should invalidate all related caches")
    void testDelete_InvalidatesAllCaches() {
        // Arrange
        Board board = createTestBoard();
        BoardMember member = createTestMember();
        board.addMember(member);

        when(mongoRepo.getById(board.getId())).thenReturn(board);
        when(mongoRepo.delete(board.getId())).thenReturn(true);

        // Act
        boolean result = cachedRepo.delete(board.getId());

        // Assert
        assertTrue(result);

        // Verify board cache was invalidated
        verify(jedis).del(CacheKeyBuilder.boardById(board.getId()));

        // Verify member query caches were invalidated
        verify(jedis).del(CacheKeyBuilder.boardsByMember(member.getAccount().getId()));

        // Verify owner query cache was invalidated
        verify(jedis).del(CacheKeyBuilder.boardsByOwner(board.getOwner().getId()));

        // Verify posts by board cache was invalidated
        verify(jedis).del(CacheKeyBuilder.postsByBoard(board.getId()));
    }
}
