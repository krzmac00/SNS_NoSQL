package org.example.Repositories.Cached;

import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.RedisSerializer;
import org.example.Config.RedisConnectionManager;
import org.example.Entities.Account;
import org.example.Entities.User;
import org.example.Repositories.MongoAccountRepository;
import org.junit.jupiter.api.*;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.exceptions.JedisConnectionException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;

class CachedAccountRepositoryTest {

    @Mock
    private MongoAccountRepository mongoRepo;

    @Mock
    private RedisConnectionManager redisManager;

    @Mock
    private Jedis jedis;

    private CachedAccountRepository cachedRepo;
    private RedisSerializer serializer;
    private AutoCloseable mocks;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        when(redisManager.getConnection()).thenReturn(jedis);
        when(redisManager.getConnection(anyBoolean())).thenReturn(jedis);
        cachedRepo = new CachedAccountRepository(mongoRepo, redisManager);
        serializer = new RedisSerializer();
    }

    @AfterEach
    void tearDown() throws Exception {
        mocks.close();
    }

    private User createTestAccount() {
        User user = new User("testuser", "test@example.com", "password123");
        user.setId(new ObjectId());
        user.setCreatedAt(Instant.now());
        user.setVersion(0);
        return user;
    }

    @Test
    @DisplayName("getById should return cached data on cache hit")
    void testGetById_CacheHit() {
        // Arrange
        User account = createTestAccount();
        String cacheKey = CacheKeyBuilder.accountById(account.getId());
        String cachedJson = serializer.serialize(account);

        when(jedis.get(cacheKey)).thenReturn(cachedJson);

        // Act
        Account result = cachedRepo.getById(account.getId());

        // Assert
        assertNotNull(result);
        assertEquals(account.getId(), result.getId());
        assertEquals(account.getEmail(), result.getEmail());
        assertEquals(account.getUsername(), result.getUsername());

        // Verify MongoDB was not called
        verify(mongoRepo, never()).getById(any(ObjectId.class));
    }

    @Test
    @DisplayName("getById should query MongoDB on cache miss and cache result")
    void testGetById_CacheMiss() {
        // Arrange
        User account = createTestAccount();
        String cacheKey = CacheKeyBuilder.accountById(account.getId());

        when(jedis.get(cacheKey)).thenReturn(null);
        when(mongoRepo.getById(account.getId())).thenReturn(account);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act
        Account result = cachedRepo.getById(account.getId());

        // Assert
        assertNotNull(result);
        assertEquals(account.getId(), result.getId());

        // Verify MongoDB was called once
        verify(mongoRepo, times(1)).getById(account.getId());

        // Verify result was cached (by ID and email)
        verify(jedis, times(1)).setex(eq(CacheKeyBuilder.accountById(account.getId())), anyLong(), anyString());
        verify(jedis, times(1)).setex(eq(CacheKeyBuilder.accountByEmail(account.getEmail())), anyLong(), anyString());
    }

    @Test
    @DisplayName("getByEmail should return cached data on cache hit")
    void testGetByEmail_CacheHit() {
        // Arrange
        User account = createTestAccount();
        String cacheKey = CacheKeyBuilder.accountByEmail(account.getEmail());
        String cachedJson = serializer.serialize(account);

        when(jedis.get(cacheKey)).thenReturn(cachedJson);

        // Act
        Account result = cachedRepo.getByEmail(account.getEmail());

        // Assert
        assertNotNull(result);
        assertEquals(account.getEmail(), result.getEmail());

        // Verify MongoDB was not called
        verify(mongoRepo, never()).getByEmail(anyString());
    }

    @Test
    @DisplayName("update should invalidate cache")
    void testUpdate_InvalidatesCache() {
        // Arrange
        User account = createTestAccount();
        when(mongoRepo.update(account)).thenReturn(true);

        // Act
        boolean result = cachedRepo.update(account);

        // Assert
        assertTrue(result);

        // Verify cache was invalidated
        verify(jedis).del(CacheKeyBuilder.accountById(account.getId()));
        verify(jedis).del(CacheKeyBuilder.accountByEmail(account.getEmail()));
    }

    @Test
    @DisplayName("delete should invalidate all cache keys")
    void testDelete_InvalidatesAllKeys() {
        // Arrange
        User account = createTestAccount();
        when(mongoRepo.getById(account.getId())).thenReturn(account);
        when(mongoRepo.delete(account.getId())).thenReturn(true);

        // Act
        boolean result = cachedRepo.delete(account.getId());

        // Assert
        assertTrue(result);

        // Verify cache was invalidated for both ID and email
        verify(jedis).del(CacheKeyBuilder.accountById(account.getId()));
        verify(jedis).del(CacheKeyBuilder.accountByEmail(account.getEmail()));
    }

    @Test
    @DisplayName("Redis failure should fall back to MongoDB")
    void testRedisFailure_FallbackToMongoDB() {
        // Arrange
        User account = createTestAccount();
        when(redisManager.getConnection()).thenThrow(new JedisConnectionException("Connection failed"));
        when(mongoRepo.getById(account.getId())).thenReturn(account);

        // Act
        Account result = cachedRepo.getById(account.getId());

        // Assert
        assertNotNull(result);
        assertEquals(account.getId(), result.getId());

        // Verify MongoDB was called
        verify(mongoRepo, times(1)).getById(account.getId());
    }

    @Test
    @DisplayName("create should cache account after successful insert")
    void testCreate_CachesAccount() {
        // Arrange
        User account = createTestAccount();
        doNothing().when(mongoRepo).create(account);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act
        cachedRepo.create(account);

        // Assert
        verify(mongoRepo, times(1)).create(account);

        // Verify result was cached by both ID and email
        verify(jedis, times(1)).setex(eq(CacheKeyBuilder.accountById(account.getId())), anyLong(), anyString());
        verify(jedis, times(1)).setex(eq(CacheKeyBuilder.accountByEmail(account.getEmail())), anyLong(), anyString());
    }

    @Test
    @DisplayName("addBoardIdToAccount should invalidate cache")
    void testAddBoardIdToAccount_InvalidatesCache() {
        // Arrange
        User account = createTestAccount();
        ObjectId boardId = new ObjectId();
        String cachedJson = serializer.serialize(account);

        when(mongoRepo.addBoardIdToAccount(account.getId(), boardId)).thenReturn(true);
        when(jedis.get(CacheKeyBuilder.accountById(account.getId()))).thenReturn(cachedJson);

        // Act
        boolean result = cachedRepo.addBoardIdToAccount(account.getId(), boardId);

        // Assert
        assertTrue(result);

        // Verify cache was invalidated
        verify(jedis).del(CacheKeyBuilder.accountById(account.getId()));
    }

    @Test
    @DisplayName("getByUsername should not cache lookup but cache result")
    void testGetByUsername_NotCachedButCachesResult() {
        // Arrange
        User account = createTestAccount();
        when(mongoRepo.getByUsername(account.getUsername())).thenReturn(account);
        when(jedis.setex(anyString(), anyLong(), anyString())).thenReturn("OK");

        // Act
        Account result = cachedRepo.getByUsername(account.getUsername());

        // Assert
        assertNotNull(result);
        assertEquals(account.getUsername(), result.getUsername());

        // Verify MongoDB was always called (no cache lookup by username)
        verify(mongoRepo, times(1)).getByUsername(account.getUsername());

        // Verify result was cached by ID and email (not username)
        verify(jedis, times(1)).setex(eq(CacheKeyBuilder.accountById(account.getId())), anyLong(), anyString());
        verify(jedis, times(1)).setex(eq(CacheKeyBuilder.accountByEmail(account.getEmail())), anyLong(), anyString());
    }
}
