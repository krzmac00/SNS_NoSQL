package org.example.Cache;

import org.example.Config.IRedisConnectionProvider;
import org.example.Entities.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import redis.clients.jedis.JedisPooled;
import redis.clients.jedis.json.Path2;

import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RedisJsonOperationsTest {

    @Mock
    private IRedisConnectionProvider connectionProvider;

    @Mock
    private JedisPooled jedisPooled;

    private RedisJsonOperations redisJsonOperations;

    @BeforeEach
    void setUp() {
        lenient().when(connectionProvider.getJedisPooled()).thenReturn(jedisPooled);
        lenient().when(connectionProvider.isHealthy()).thenReturn(true);
        redisJsonOperations = new RedisJsonOperations(connectionProvider);
    }

    // ============ jsonSet Tests ============

    @Test
    void testJsonSet_WithTtl_SetsJsonAndExpire() {
        String key = "test:key";
        User entity = createTestUser();
        long ttl = 1800L;

        boolean result = redisJsonOperations.jsonSet(key, entity, ttl);

        assertTrue(result);
        verify(jedisPooled).jsonSetWithEscape(eq(key), any(Path2.class), anyString());
        verify(jedisPooled).expire(key, ttl);
    }

    @Test
    void testJsonSet_WithZeroTtl_SetsJsonWithoutExpire() {
        String key = "test:key";
        User entity = createTestUser();
        long ttl = 0L;

        boolean result = redisJsonOperations.jsonSet(key, entity, ttl);

        assertTrue(result);
        verify(jedisPooled).jsonSetWithEscape(eq(key), any(Path2.class), anyString());
        verify(jedisPooled, never()).expire(anyString(), anyLong());
    }

    @Test
    void testJsonSet_WithDefaultTtl_UsesDefaultTtlValue() {
        String key = "test:key";
        User entity = createTestUser();

        boolean result = redisJsonOperations.jsonSet(key, entity);

        assertTrue(result);
        verify(jedisPooled).jsonSetWithEscape(eq(key), any(Path2.class), anyString());
        verify(jedisPooled).expire(key, 3600L);
    }

    @Test
    void testJsonSet_JedisException_ReturnsFalse() {
        String key = "test:key";
        User entity = createTestUser();

        doThrow(new RuntimeException("Redis connection failed"))
                .when(jedisPooled).jsonSetWithEscape(anyString(), any(Path2.class), anyString());

        boolean result = redisJsonOperations.jsonSet(key, entity, 1800L);

        assertFalse(result);
    }

    // ============ jsonGet Tests ============

    @Test
    void testJsonGet_KeyExists_ReturnsDeserializedObject() {
        String key = "test:key";
        // Jackson polymorphic typing uses @class property
        String jsonResponse = "{\"@class\":\"org.example.Entities.User\",\"username\":\"testuser\",\"email\":\"test@example.com\",\"password\":\"password123\"}";

        when(jedisPooled.jsonGet(eq(key), any(Path2.class))).thenReturn(jsonResponse);

        Optional<User> result = redisJsonOperations.jsonGet(key, User.class);

        assertTrue(result.isPresent());
        assertEquals("testuser", result.get().getUsername());
        assertEquals("test@example.com", result.get().getEmail());
    }

    @Test
    void testJsonGet_KeyNotExists_ReturnsEmptyOptional() {
        String key = "test:key";

        when(jedisPooled.jsonGet(eq(key), any(Path2.class))).thenReturn(null);

        Optional<User> result = redisJsonOperations.jsonGet(key, User.class);

        assertFalse(result.isPresent());
    }

    @Test
    void testJsonGet_JedisException_ReturnsEmptyOptional() {
        String key = "test:key";

        when(jedisPooled.jsonGet(eq(key), any(Path2.class)))
                .thenThrow(new RuntimeException("Redis connection failed"));

        Optional<User> result = redisJsonOperations.jsonGet(key, User.class);

        assertFalse(result.isPresent());
    }

    // ============ jsonGetRaw Tests ============

    @Test
    void testJsonGetRaw_KeyExists_ReturnsRawString() {
        String key = "test:key";
        String jsonResponse = "{\"username\":\"testuser\"}";

        when(jedisPooled.jsonGet(eq(key), any(Path2.class))).thenReturn(jsonResponse);

        Optional<String> result = redisJsonOperations.jsonGetRaw(key);

        assertTrue(result.isPresent());
        assertEquals(jsonResponse, result.get());
    }

    @Test
    void testJsonGetRaw_KeyNotExists_ReturnsEmptyOptional() {
        String key = "test:key";

        when(jedisPooled.jsonGet(eq(key), any(Path2.class))).thenReturn(null);

        Optional<String> result = redisJsonOperations.jsonGetRaw(key);

        assertFalse(result.isPresent());
    }

    @Test
    void testJsonGetRaw_JedisException_ReturnsEmptyOptional() {
        String key = "test:key";

        when(jedisPooled.jsonGet(eq(key), any(Path2.class)))
                .thenThrow(new RuntimeException("Redis connection failed"));

        Optional<String> result = redisJsonOperations.jsonGetRaw(key);

        assertFalse(result.isPresent());
    }

    @Test
    void testJsonGetRaw_WithPath_ReturnsPathValue() {
        String key = "test:key";
        String path = "$.posts";
        String jsonResponse = "[{\"content\":\"test post\"}]";

        when(jedisPooled.jsonGet(eq(key), any(Path2.class))).thenReturn(jsonResponse);

        Optional<String> result = redisJsonOperations.jsonGetRaw(key, path);

        assertTrue(result.isPresent());
        assertEquals(jsonResponse, result.get());
    }

    @Test
    void testJsonGetRaw_WithPath_NotExists_ReturnsEmptyOptional() {
        String key = "test:key";
        String path = "$.posts";

        when(jedisPooled.jsonGet(eq(key), any(Path2.class))).thenReturn(null);

        Optional<String> result = redisJsonOperations.jsonGetRaw(key, path);

        assertFalse(result.isPresent());
    }

    // ============ jsonGetRawMultiple Tests ============

    @Test
    void testJsonGetRawMultiple_AllKeysExist_ReturnsAllValues() {
        String key1 = "test:key1";
        String key2 = "test:key2";
        String json1 = "{\"id\":\"1\"}";
        String json2 = "{\"id\":\"2\"}";

        when(jedisPooled.jsonGet(eq(key1), any(Path2.class))).thenReturn(json1);
        when(jedisPooled.jsonGet(eq(key2), any(Path2.class))).thenReturn(json2);

        Map<String, String> result = redisJsonOperations.jsonGetRawMultiple(key1, key2);

        assertEquals(2, result.size());
        assertEquals(json1, result.get(key1));
        assertEquals(json2, result.get(key2));
    }

    @Test
    void testJsonGetRawMultiple_SomeKeysExist_ReturnsExistingOnly() {
        String key1 = "test:key1";
        String key2 = "test:key2";
        String json1 = "{\"id\":\"1\"}";

        when(jedisPooled.jsonGet(eq(key1), any(Path2.class))).thenReturn(json1);
        when(jedisPooled.jsonGet(eq(key2), any(Path2.class))).thenReturn(null);

        Map<String, String> result = redisJsonOperations.jsonGetRawMultiple(key1, key2);

        assertEquals(1, result.size());
        assertEquals(json1, result.get(key1));
        assertNull(result.get(key2));
    }

    @Test
    void testJsonGetRawMultiple_NoKeysExist_ReturnsEmptyMap() {
        String key1 = "test:key1";
        String key2 = "test:key2";

        when(jedisPooled.jsonGet(anyString(), any(Path2.class))).thenReturn(null);

        Map<String, String> result = redisJsonOperations.jsonGetRawMultiple(key1, key2);

        assertTrue(result.isEmpty());
    }

    // ============ jsonDel Tests ============

    @Test
    void testJsonDel_Success_ReturnsTrue() {
        String key = "test:key";

        boolean result = redisJsonOperations.jsonDel(key);

        assertTrue(result);
        verify(jedisPooled).jsonDel(key);
    }

    @Test
    void testJsonDel_JedisException_ReturnsFalse() {
        String key = "test:key";

        doThrow(new RuntimeException("Redis connection failed"))
                .when(jedisPooled).jsonDel(anyString());

        boolean result = redisJsonOperations.jsonDel(key);

        assertFalse(result);
    }

    // ============ jsonSetPath Tests ============

    @Test
    void testJsonSetPath_Success_SetsValueAtPath() {
        String key = "test:key";
        String path = "$.username";
        String value = "newuser";

        boolean result = redisJsonOperations.jsonSetPath(key, path, value);

        assertTrue(result);
        verify(jedisPooled).jsonSetWithEscape(eq(key), any(Path2.class), anyString());
    }

    @Test
    void testJsonSetPath_JedisException_ReturnsFalse() {
        String key = "test:key";
        String path = "$.username";
        String value = "newuser";

        doThrow(new RuntimeException("Redis connection failed"))
                .when(jedisPooled).jsonSetWithEscape(anyString(), any(Path2.class), anyString());

        boolean result = redisJsonOperations.jsonSetPath(key, path, value);

        assertFalse(result);
    }

    // ============ jsonArrAppend Tests ============

    @Test
    void testJsonArrAppend_Success_AppendsElement() {
        String key = "test:key";
        String path = "$.items";
        String element = "newItem";

        boolean result = redisJsonOperations.jsonArrAppend(key, path, element);

        assertTrue(result);
        verify(jedisPooled).jsonArrAppendWithEscape(eq(key), any(Path2.class), anyString());
    }

    @Test
    void testJsonArrAppend_JedisException_ReturnsFalse() {
        String key = "test:key";
        String path = "$.items";
        String element = "newItem";

        doThrow(new RuntimeException("Redis connection failed"))
                .when(jedisPooled).jsonArrAppendWithEscape(anyString(), any(Path2.class), anyString());

        boolean result = redisJsonOperations.jsonArrAppend(key, path, element);

        assertFalse(result);
    }

    // ============ jsonNumIncrBy Tests ============

    @Test
    void testJsonNumIncrBy_Success_IncrementsValue() {
        String key = "test:key";
        String path = "$.count";
        long value = 5L;

        boolean result = redisJsonOperations.jsonNumIncrBy(key, path, value);

        assertTrue(result);
        // Jedis jsonNumIncrBy uses double internally
        verify(jedisPooled).jsonNumIncrBy(eq(key), any(Path2.class), eq(5.0d));
    }

    @Test
    void testJsonNumIncrBy_JedisException_ReturnsFalse() {
        String key = "test:key";
        String path = "$.count";
        long value = 5L;

        doThrow(new RuntimeException("Redis connection failed"))
                .when(jedisPooled).jsonNumIncrBy(anyString(), any(Path2.class), anyDouble());

        boolean result = redisJsonOperations.jsonNumIncrBy(key, path, value);

        assertFalse(result);
    }

    // ============ exists Tests ============

    @Test
    void testExists_KeyExists_ReturnsTrue() {
        String key = "test:key";

        when(jedisPooled.exists(key)).thenReturn(true);

        boolean result = redisJsonOperations.exists(key);

        assertTrue(result);
    }

    @Test
    void testExists_KeyNotExists_ReturnsFalse() {
        String key = "test:key";

        when(jedisPooled.exists(key)).thenReturn(false);

        boolean result = redisJsonOperations.exists(key);

        assertFalse(result);
    }

    @Test
    void testExists_JedisException_ReturnsFalse() {
        String key = "test:key";

        when(jedisPooled.exists(anyString()))
                .thenThrow(new RuntimeException("Redis connection failed"));

        boolean result = redisJsonOperations.exists(key);

        assertFalse(result);
    }

    // ============ deleteByPattern Tests ============

    @Test
    void testDeleteByPattern_MatchingKeys_DeletesAndReturnsCount() {
        String pattern = "test:*";
        Set<String> keys = new HashSet<>();
        keys.add("test:key1");
        keys.add("test:key2");

        when(jedisPooled.keys(pattern)).thenReturn(keys);

        int result = redisJsonOperations.deleteByPattern(pattern);

        assertEquals(2, result);
        verify(jedisPooled).del(any(String[].class));
    }

    @Test
    void testDeleteByPattern_NoMatchingKeys_ReturnsZero() {
        String pattern = "test:*";
        Set<String> keys = new HashSet<>();

        when(jedisPooled.keys(pattern)).thenReturn(keys);

        int result = redisJsonOperations.deleteByPattern(pattern);

        assertEquals(0, result);
        verify(jedisPooled, never()).del(any(String[].class));
    }

    @Test
    void testDeleteByPattern_JedisException_ReturnsZero() {
        String pattern = "test:*";

        when(jedisPooled.keys(anyString()))
                .thenThrow(new RuntimeException("Redis connection failed"));

        int result = redisJsonOperations.deleteByPattern(pattern);

        assertEquals(0, result);
    }

    // ============ isAvailable Tests ============

    @Test
    void testIsAvailable_HealthyConnection_ReturnsTrue() {
        when(connectionProvider.isHealthy()).thenReturn(true);

        boolean result = redisJsonOperations.isAvailable();

        assertTrue(result);
    }

    @Test
    void testIsAvailable_UnhealthyConnection_ReturnsFalse() {
        when(connectionProvider.isHealthy()).thenReturn(false);

        boolean result = redisJsonOperations.isAvailable();

        assertFalse(result);
    }

    // ============ getDefaultTtl Tests ============

    @Test
    void testGetDefaultTtl_ReturnsDefaultValue() {
        long result = redisJsonOperations.getDefaultTtl();

        assertEquals(3600L, result);
    }

    // ============ getJedis Tests ============

    @Test
    void testGetJedis_JedisPooledNull_ReturnsEmptyOrFalse() {
        // When JedisPooled is null, operations should handle gracefully
        when(connectionProvider.getJedisPooled()).thenReturn(null);

        RedisJsonOperations ops = new RedisJsonOperations(connectionProvider);

        // jsonGet should return empty (exception is caught internally)
        Optional<User> result = ops.jsonGet("key", User.class);
        assertFalse(result.isPresent());

        // jsonSet should return false
        assertFalse(ops.jsonSet("key", new User("test", "test@example.com", "pass")));

        // exists should return false
        assertFalse(ops.exists("key"));
    }

    // ============ Helper Methods ============

    private User createTestUser() {
        return new User("testuser", "test@example.com", "password123");
    }
}
