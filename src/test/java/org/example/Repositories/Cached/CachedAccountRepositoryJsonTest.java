package org.example.Repositories.Cached;

import org.bson.types.ObjectId;
import org.example.Cache.CacheKeyBuilder;
import org.example.Cache.RedisJsonOperations;
import org.example.Entities.Account;
import org.example.Entities.User;
import org.example.Repositories.Interfaces.IAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CachedAccountRepositoryJsonTest {

    @Mock
    private IAccountRepository delegate;

    @Mock
    private RedisJsonOperations redis;

    private CachedAccountRepository repository;

    private static final long TTL_SECONDS = 3600L;

    @BeforeEach
    void setUp() {
        repository = new CachedAccountRepository(delegate, redis, TTL_SECONDS);
        lenient().when(redis.isAvailable()).thenReturn(true);
    }

    // ============ getByIdAsJson Tests ============

    @Test
    void testGetByIdAsJson_CacheHit_ReturnsRawJson() {
        ObjectId userId = new ObjectId();
        String cacheKey = CacheKeyBuilder.accountById(userId);
        String cachedJson = "{\"username\":\"testuser\",\"email\":\"test@example.com\"}";

        when(redis.jsonGetRaw(cacheKey)).thenReturn(Optional.of(cachedJson));

        Optional<String> result = repository.getByIdAsJson(userId);

        assertTrue(result.isPresent());
        assertEquals(cachedJson, result.get());
        verify(delegate, never()).getById(any());
    }

    @Test
    void testGetByIdAsJson_CacheMiss_FetchesAndCaches_ReturnsJson() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String cacheKey = CacheKeyBuilder.accountById(userId);
        String expectedJson = "{\"username\":\"testuser\"}";

        when(redis.jsonGetRaw(cacheKey))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(expectedJson));
        when(delegate.getById(userId)).thenReturn(user);

        Optional<String> result = repository.getByIdAsJson(userId);

        assertTrue(result.isPresent());
        verify(delegate).getById(userId);
        verify(redis).jsonSet(eq(cacheKey), eq(user));
    }

    @Test
    void testGetByIdAsJson_NotFound_ReturnsEmptyOptional() {
        ObjectId userId = new ObjectId();
        String cacheKey = CacheKeyBuilder.accountById(userId);

        when(redis.jsonGetRaw(cacheKey)).thenReturn(Optional.empty());
        when(delegate.getById(userId)).thenReturn(null);

        Optional<String> result = repository.getByIdAsJson(userId);

        assertFalse(result.isPresent());
        verify(redis, never()).jsonSet(anyString(), any());
    }

    // ============ getByEmailAsJson Tests ============

    @Test
    void testGetByEmailAsJson_CacheHit_ReturnsJsonViaIdLookup() {
        ObjectId userId = new ObjectId();
        String email = "test@example.com";
        String emailKey = CacheKeyBuilder.accountByEmail(email);
        String idKey = CacheKeyBuilder.accountById(userId);
        String cachedJson = "{\"username\":\"testuser\"}";

        when(redis.jsonGetRaw(emailKey)).thenReturn(Optional.of("\"" + userId.toHexString() + "\""));
        when(redis.jsonGetRaw(idKey)).thenReturn(Optional.of(cachedJson));

        Optional<String> result = repository.getByEmailAsJson(email);

        assertTrue(result.isPresent());
        assertEquals(cachedJson, result.get());
        verify(delegate, never()).getByEmail(any());
    }

    @Test
    void testGetByEmailAsJson_CacheMiss_FetchesCachesReturnsJson() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String email = "test@example.com";
        String emailKey = CacheKeyBuilder.accountByEmail(email);
        String idKey = CacheKeyBuilder.accountById(userId);
        String expectedJson = "{\"username\":\"testuser\"}";

        when(redis.jsonGetRaw(emailKey)).thenReturn(Optional.empty());
        when(delegate.getByEmail(email)).thenReturn(user);
        when(redis.jsonGetRaw(idKey)).thenReturn(Optional.of(expectedJson));

        Optional<String> result = repository.getByEmailAsJson(email);

        assertTrue(result.isPresent());
        verify(delegate).getByEmail(email);
        verify(redis).jsonSet(eq(idKey), eq(user));
        verify(redis).jsonSet(eq(emailKey), eq(userId.toHexString()));
    }

    @Test
    void testGetByEmailAsJson_NotFound_ReturnsEmptyOptional() {
        String email = "notfound@example.com";
        String emailKey = CacheKeyBuilder.accountByEmail(email);

        when(redis.jsonGetRaw(emailKey)).thenReturn(Optional.empty());
        when(delegate.getByEmail(email)).thenReturn(null);

        Optional<String> result = repository.getByEmailAsJson(email);

        assertFalse(result.isPresent());
    }

    // ============ getByUsernameAsJson Tests ============

    @Test
    void testGetByUsernameAsJson_CacheHit_ReturnsJsonViaIdLookup() {
        ObjectId userId = new ObjectId();
        String username = "testuser";
        String usernameKey = CacheKeyBuilder.accountByUsername(username);
        String idKey = CacheKeyBuilder.accountById(userId);
        String cachedJson = "{\"username\":\"testuser\"}";

        when(redis.jsonGetRaw(usernameKey)).thenReturn(Optional.of("\"" + userId.toHexString() + "\""));
        when(redis.jsonGetRaw(idKey)).thenReturn(Optional.of(cachedJson));

        Optional<String> result = repository.getByUsernameAsJson(username);

        assertTrue(result.isPresent());
        assertEquals(cachedJson, result.get());
        verify(delegate, never()).getByUsername(any());
    }

    @Test
    void testGetByUsernameAsJson_CacheMiss_FetchesCachesReturnsJson() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String username = "testuser";
        String usernameKey = CacheKeyBuilder.accountByUsername(username);
        String idKey = CacheKeyBuilder.accountById(userId);
        String expectedJson = "{\"username\":\"testuser\"}";

        when(redis.jsonGetRaw(usernameKey)).thenReturn(Optional.empty());
        when(delegate.getByUsername(username)).thenReturn(user);
        when(redis.jsonGetRaw(idKey)).thenReturn(Optional.of(expectedJson));

        Optional<String> result = repository.getByUsernameAsJson(username);

        assertTrue(result.isPresent());
        verify(delegate).getByUsername(username);
        verify(redis).jsonSet(eq(idKey), eq(user));
        verify(redis).jsonSet(eq(usernameKey), eq(userId.toHexString()));
    }

    @Test
    void testGetByUsernameAsJson_NotFound_ReturnsEmptyOptional() {
        String username = "notfound";
        String usernameKey = CacheKeyBuilder.accountByUsername(username);

        when(redis.jsonGetRaw(usernameKey)).thenReturn(Optional.empty());
        when(delegate.getByUsername(username)).thenReturn(null);

        Optional<String> result = repository.getByUsernameAsJson(username);

        assertFalse(result.isPresent());
    }

    // ============ getAllAsJson Tests ============

    @Test
    void testGetAllAsJson_ReturnsSerializedList() {
        User user1 = createTestUser();
        user1.setId(new ObjectId());
        User user2 = new User("user2", "user2@example.com", "pass123");
        user2.setId(new ObjectId());
        List<Account> accounts = Arrays.asList(user1, user2);

        when(delegate.getAll()).thenReturn(accounts);

        String result = repository.getAllAsJson();

        assertNotNull(result);
        assertFalse(result.isEmpty());
        assertNotEquals("[]", result);
    }

    @Test
    void testGetAllAsJson_CachesEachAccount() {
        User user1 = createTestUser();
        user1.setId(new ObjectId());
        User user2 = new User("user2", "user2@example.com", "pass123");
        user2.setId(new ObjectId());
        List<Account> accounts = Arrays.asList(user1, user2);

        when(delegate.getAll()).thenReturn(accounts);

        repository.getAllAsJson();

        verify(redis).jsonSet(eq(CacheKeyBuilder.accountById(user1.getId())), eq(user1));
        verify(redis).jsonSet(eq(CacheKeyBuilder.accountById(user2.getId())), eq(user2));
    }

    @Test
    void testGetAllAsJson_EmptyList_ReturnsEmptyArray() {
        when(delegate.getAll()).thenReturn(Collections.emptyList());

        String result = repository.getAllAsJson();

        // JsonSerializer with polymorphic typing includes type info
        assertTrue(result.contains("[]"), "Result should represent an empty array");
    }

    // ============ Helper Methods ============

    private User createTestUser() {
        return new User("testuser", "test@example.com", "password123");
    }
}
