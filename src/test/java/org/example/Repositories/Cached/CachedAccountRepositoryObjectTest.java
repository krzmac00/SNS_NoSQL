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
class CachedAccountRepositoryObjectTest {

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

    // ============ create Tests ============

    @Test
    void testCreate_WithValidAccount_DelegatesToRepositoryAndCaches() {
        User user = createTestUser();
        user.setId(new ObjectId());
        String expectedKey = CacheKeyBuilder.accountById(user.getId());

        repository.create(user);

        verify(delegate).create(user);
        verify(redis).jsonSet(eq(expectedKey), eq(user), eq(TTL_SECONDS));
    }

    @Test
    void testCreate_WithNullId_DoesNotCache() {
        User user = createTestUser();
        user.setId(null);

        repository.create(user);

        verify(delegate).create(user);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    @Test
    void testCreate_InvalidatesListCaches() {
        User user = createTestUser();
        user.setId(new ObjectId());

        repository.create(user);

        verify(redis).jsonDel(CacheKeyBuilder.allAccounts());
    }

    @Test
    void testCreate_WithRedisUnavailable_StillCreatesInDelegate() {
        User user = createTestUser();
        user.setId(new ObjectId());
        when(redis.isAvailable()).thenReturn(false);

        repository.create(user);

        verify(delegate).create(user);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ getById Tests ============

    @Test
    void testGetById_CacheHit_ReturnsCachedAccount() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String cacheKey = CacheKeyBuilder.accountById(userId);

        when(redis.jsonGet(cacheKey, Account.class)).thenReturn(Optional.of(user));

        Account result = repository.getById(userId);

        assertNotNull(result);
        assertEquals(userId, result.getId());
        assertEquals("testuser", result.getUsername());
        verify(delegate, never()).getById(any());
    }

    @Test
    void testGetById_CacheMiss_FetchesFromDelegateAndCaches() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String cacheKey = CacheKeyBuilder.accountById(userId);

        when(redis.jsonGet(cacheKey, Account.class)).thenReturn(Optional.empty());
        when(delegate.getById(userId)).thenReturn(user);

        Account result = repository.getById(userId);

        assertNotNull(result);
        assertEquals(userId, result.getId());
        verify(delegate).getById(userId);
        verify(redis).jsonSet(eq(cacheKey), eq(user), eq(TTL_SECONDS));
    }

    @Test
    void testGetById_CacheMiss_AccountNotFound_ReturnsNull() {
        ObjectId userId = new ObjectId();
        String cacheKey = CacheKeyBuilder.accountById(userId);

        when(redis.jsonGet(cacheKey, Account.class)).thenReturn(Optional.empty());
        when(delegate.getById(userId)).thenReturn(null);

        Account result = repository.getById(userId);

        assertNull(result);
        verify(delegate).getById(userId);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ getByEmail Tests ============

    @Test
    void testGetByEmail_CacheHitWithIdRef_ReturnsAccountById() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String email = "test@example.com";
        String emailKey = CacheKeyBuilder.accountByEmail(email);
        String idKey = CacheKeyBuilder.accountById(userId);

        when(redis.jsonGet(emailKey, String.class)).thenReturn(Optional.of(userId.toHexString()));
        when(redis.jsonGet(idKey, Account.class)).thenReturn(Optional.of(user));

        Account result = repository.getByEmail(email);

        assertNotNull(result);
        assertEquals(userId, result.getId());
        verify(delegate, never()).getByEmail(any());
    }

    @Test
    void testGetByEmail_CacheMiss_FetchesFromDelegate() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String email = "test@example.com";
        String emailKey = CacheKeyBuilder.accountByEmail(email);

        when(redis.jsonGet(emailKey, String.class)).thenReturn(Optional.empty());
        when(delegate.getByEmail(email)).thenReturn(user);

        Account result = repository.getByEmail(email);

        assertNotNull(result);
        verify(delegate).getByEmail(email);
    }

    @Test
    void testGetByEmail_CacheMiss_CachesIdReferenceAndAccount() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String email = "test@example.com";
        String emailKey = CacheKeyBuilder.accountByEmail(email);
        String idKey = CacheKeyBuilder.accountById(userId);

        when(redis.jsonGet(emailKey, String.class)).thenReturn(Optional.empty());
        when(delegate.getByEmail(email)).thenReturn(user);

        repository.getByEmail(email);

        verify(redis).jsonSet(eq(idKey), eq(user), eq(TTL_SECONDS));
        verify(redis).jsonSet(eq(emailKey), eq(userId.toHexString()), eq(TTL_SECONDS));
    }

    @Test
    void testGetByEmail_NotFound_ReturnsNull() {
        String email = "notfound@example.com";
        String emailKey = CacheKeyBuilder.accountByEmail(email);

        when(redis.jsonGet(emailKey, String.class)).thenReturn(Optional.empty());
        when(delegate.getByEmail(email)).thenReturn(null);

        Account result = repository.getByEmail(email);

        assertNull(result);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ getByUsername Tests ============

    @Test
    void testGetByUsername_CacheHitWithIdRef_ReturnsAccountById() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String username = "testuser";
        String usernameKey = CacheKeyBuilder.accountByUsername(username);
        String idKey = CacheKeyBuilder.accountById(userId);

        when(redis.jsonGet(usernameKey, String.class)).thenReturn(Optional.of(userId.toHexString()));
        when(redis.jsonGet(idKey, Account.class)).thenReturn(Optional.of(user));

        Account result = repository.getByUsername(username);

        assertNotNull(result);
        assertEquals(userId, result.getId());
        verify(delegate, never()).getByUsername(any());
    }

    @Test
    void testGetByUsername_CacheMiss_FetchesAndCaches() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String username = "testuser";
        String usernameKey = CacheKeyBuilder.accountByUsername(username);
        String idKey = CacheKeyBuilder.accountById(userId);

        when(redis.jsonGet(usernameKey, String.class)).thenReturn(Optional.empty());
        when(delegate.getByUsername(username)).thenReturn(user);

        Account result = repository.getByUsername(username);

        assertNotNull(result);
        verify(redis).jsonSet(eq(idKey), eq(user), eq(TTL_SECONDS));
        verify(redis).jsonSet(eq(usernameKey), eq(userId.toHexString()), eq(TTL_SECONDS));
    }

    // ============ getAll Tests ============

    @Test
    void testGetAll_ReturnsFromDelegateAndCachesEachAccount() {
        User user1 = createTestUser();
        user1.setId(new ObjectId());
        User user2 = new User("user2", "user2@example.com", "pass123");
        user2.setId(new ObjectId());
        List<Account> accounts = Arrays.asList(user1, user2);

        when(delegate.getAll()).thenReturn(accounts);

        List<Account> result = repository.getAll();

        assertEquals(2, result.size());
        verify(redis).jsonSet(eq(CacheKeyBuilder.accountById(user1.getId())), eq(user1), eq(TTL_SECONDS));
        verify(redis).jsonSet(eq(CacheKeyBuilder.accountById(user2.getId())), eq(user2), eq(TTL_SECONDS));
    }

    @Test
    void testGetAll_EmptyList_ReturnsEmptyList() {
        when(delegate.getAll()).thenReturn(Collections.emptyList());

        List<Account> result = repository.getAll();

        assertTrue(result.isEmpty());
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ update Tests ============

    @Test
    void testUpdate_Success_UpdatesCacheWithNewData() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String cacheKey = CacheKeyBuilder.accountById(userId);

        when(delegate.update(user)).thenReturn(true);

        boolean result = repository.update(user);

        assertTrue(result);
        verify(redis).jsonSet(eq(cacheKey), eq(user), eq(TTL_SECONDS));
    }

    @Test
    void testUpdate_Failure_DoesNotUpdateCache() {
        User user = createTestUser();
        user.setId(new ObjectId());

        when(delegate.update(user)).thenReturn(false);

        boolean result = repository.update(user);

        assertFalse(result);
        verify(redis, never()).jsonSet(anyString(), any(), anyLong());
    }

    // ============ delete Tests ============

    @Test
    void testDelete_Success_InvalidatesAllRelatedCacheKeys() {
        User user = createTestUser();
        ObjectId userId = new ObjectId();
        user.setId(userId);
        String idKey = CacheKeyBuilder.accountById(userId);
        String emailKey = CacheKeyBuilder.accountByEmail(user.getEmail());
        String usernameKey = CacheKeyBuilder.accountByUsername(user.getUsername());

        when(redis.jsonGet(idKey, Account.class)).thenReturn(Optional.of(user));
        when(delegate.delete(userId)).thenReturn(true);

        boolean result = repository.delete(userId);

        assertTrue(result);
        verify(redis).jsonDel(idKey);
        verify(redis).jsonDel(emailKey);
        verify(redis).jsonDel(usernameKey);
    }

    @Test
    void testDelete_Failure_DoesNotInvalidateCache() {
        ObjectId userId = new ObjectId();
        String idKey = CacheKeyBuilder.accountById(userId);

        when(redis.jsonGet(idKey, Account.class)).thenReturn(Optional.empty());
        when(delegate.getById(userId)).thenReturn(null);
        when(delegate.delete(userId)).thenReturn(false);

        boolean result = repository.delete(userId);

        assertFalse(result);
        verify(redis, never()).jsonDel(anyString());
    }

    // ============ addBoardIdToAccount Tests ============

    @Test
    void testAddBoardIdToAccount_Success_AppendsToArrayInCache() {
        ObjectId accountId = new ObjectId();
        ObjectId boardId = new ObjectId();
        String cacheKey = CacheKeyBuilder.accountById(accountId);

        when(delegate.addBoardIdToAccount(accountId, boardId)).thenReturn(true);
        when(redis.exists(cacheKey)).thenReturn(true);

        boolean result = repository.addBoardIdToAccount(accountId, boardId);

        assertTrue(result);
        verify(redis).jsonArrAppend(cacheKey, "$.boardIds", boardId.toHexString());
    }

    @Test
    void testAddBoardIdToAccount_Success_CacheNotExists_NoArrayAppend() {
        ObjectId accountId = new ObjectId();
        ObjectId boardId = new ObjectId();
        String cacheKey = CacheKeyBuilder.accountById(accountId);

        when(delegate.addBoardIdToAccount(accountId, boardId)).thenReturn(true);
        when(redis.exists(cacheKey)).thenReturn(false);

        boolean result = repository.addBoardIdToAccount(accountId, boardId);

        assertTrue(result);
        verify(redis, never()).jsonArrAppend(anyString(), anyString(), any());
    }

    @Test
    void testAddBoardIdToAccount_Failure_DoesNotModifyCache() {
        ObjectId accountId = new ObjectId();
        ObjectId boardId = new ObjectId();

        when(delegate.addBoardIdToAccount(accountId, boardId)).thenReturn(false);

        boolean result = repository.addBoardIdToAccount(accountId, boardId);

        assertFalse(result);
        verify(redis, never()).jsonArrAppend(anyString(), anyString(), any());
    }

    // ============ removeBoardIdFromAccount Tests ============

    @Test
    void testRemoveBoardIdFromAccount_Success_RefreshesCache() {
        ObjectId accountId = new ObjectId();
        ObjectId boardId = new ObjectId();
        String cacheKey = CacheKeyBuilder.accountById(accountId);

        when(delegate.removeBoardIdFromAccount(accountId, boardId)).thenReturn(true);

        boolean result = repository.removeBoardIdFromAccount(accountId, boardId);

        assertTrue(result);
        verify(redis).jsonDel(cacheKey);
    }

    // ============ addPostIdToAccount Tests ============

    @Test
    void testAddPostIdToAccount_Success_AppendsToArrayInCache() {
        ObjectId accountId = new ObjectId();
        ObjectId postId = new ObjectId();
        String cacheKey = CacheKeyBuilder.accountById(accountId);

        when(delegate.addPostIdToAccount(accountId, postId)).thenReturn(true);
        when(redis.exists(cacheKey)).thenReturn(true);

        boolean result = repository.addPostIdToAccount(accountId, postId);

        assertTrue(result);
        verify(redis).jsonArrAppend(cacheKey, "$.postIds", postId.toHexString());
    }

    // ============ removePostIdFromAccount Tests ============

    @Test
    void testRemovePostIdFromAccount_Success_RefreshesCache() {
        ObjectId accountId = new ObjectId();
        ObjectId postId = new ObjectId();
        String cacheKey = CacheKeyBuilder.accountById(accountId);

        when(delegate.removePostIdFromAccount(accountId, postId)).thenReturn(true);

        boolean result = repository.removePostIdFromAccount(accountId, postId);

        assertTrue(result);
        verify(redis).jsonDel(cacheKey);
    }

    // ============ addCommentIdToAccount Tests ============

    @Test
    void testAddCommentIdToAccount_Success_AppendsToArrayInCache() {
        ObjectId accountId = new ObjectId();
        ObjectId commentId = new ObjectId();
        String cacheKey = CacheKeyBuilder.accountById(accountId);

        when(delegate.addCommentIdToAccount(accountId, commentId)).thenReturn(true);
        when(redis.exists(cacheKey)).thenReturn(true);

        boolean result = repository.addCommentIdToAccount(accountId, commentId);

        assertTrue(result);
        verify(redis).jsonArrAppend(cacheKey, "$.commentIds", commentId.toHexString());
    }

    // ============ removeCommentIdFromAccount Tests ============

    @Test
    void testRemoveCommentIdFromAccount_Success_RefreshesCache() {
        ObjectId accountId = new ObjectId();
        ObjectId commentId = new ObjectId();
        String cacheKey = CacheKeyBuilder.accountById(accountId);

        when(delegate.removeCommentIdFromAccount(accountId, commentId)).thenReturn(true);

        boolean result = repository.removeCommentIdFromAccount(accountId, commentId);

        assertTrue(result);
        verify(redis).jsonDel(cacheKey);
    }

    // ============ Helper Methods ============

    private User createTestUser() {
        return new User("testuser", "test@example.com", "password123");
    }
}
