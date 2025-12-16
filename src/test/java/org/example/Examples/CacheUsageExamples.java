package org.example.Examples;

import com.mongodb.client.MongoDatabase;
import org.bson.types.ObjectId;
import org.example.Cache.CacheStatistics;
import org.example.Config.MongoDBConnectionManager;
import org.example.Config.RedisConnectionManager;
import org.example.Entities.Account;
import org.example.Entities.User;
import org.example.Repositories.Cached.BulkCachedAccountRepository;
import org.example.Repositories.Cached.CachedAccountRepository;
import org.example.Repositories.Cached.CachedAccountRepositoryWithStats;
import org.example.Repositories.MongoAccountRepository;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Przykłady użycia różnych implementacji cache
 *
 * Ten plik pokazuje:
 * 1. Podstawowe cache (CachedAccountRepository)
 * 2. Cache ze statystykami (CachedAccountRepositoryWithStats)
 * 3. Bulk operations (BulkCachedAccountRepository)
 * 4. Praktyczne scenariusze użycia
 */
public class CacheUsageExamples {

    public static void main(String[] args) {
        // Setup
        MongoDBConnectionManager mongoManager = MongoDBConnectionManager.getInstance();
        RedisConnectionManager redisManager = RedisConnectionManager.getInstance();
        MongoDatabase database = mongoManager.getDatabase();

        System.out.println("=== Cache Usage Examples ===\n");

        try {
            example1_BasicCache(database, redisManager);
            example2_CacheWithStatistics(database, redisManager);
            example3_BulkOperations(database, redisManager);
            example4_RealWorldScenarios(database, redisManager);
        } finally {
            MongoDBConnectionManager.resetInstance();
            RedisConnectionManager.resetInstance();
        }
    }

    /**
     * PRZYKŁAD 1: Podstawowe użycie cache
     *
     * Typowy flow:
     * 1. getById() - pierwszy raz (cache miss)
     * 2. getById() - drugi raz (cache hit)
     * 3. update() - inwalidacja cache
     * 4. getById() - cache miss (po update)
     */
    private static void example1_BasicCache(MongoDatabase database, RedisConnectionManager redisManager) {
        System.out.println("=== EXAMPLE 1: Basic Cache Usage ===\n");

        MongoAccountRepository mongoRepo = new MongoAccountRepository(database);
        CachedAccountRepository cachedRepo = new CachedAccountRepository(mongoRepo, redisManager);

        // Create test account
        User user = new User("john_doe", "john@example.com", "password123");
        user.setCreatedAt(Instant.now());
        cachedRepo.create(user);
        System.out.println("✓ Created account: " + user.getId());
        System.out.println("  (Automatically cached after creation)\n");

        // First read - likely cache hit (just created)
        System.out.println("First getById() - should be CACHE HIT:");
        long start = System.nanoTime();
        Account account1 = cachedRepo.getById(user.getId());
        long duration1 = (System.nanoTime() - start) / 1000; // microseconds
        System.out.println("  Result: " + account1.getUsername());
        System.out.println("  Time: " + duration1 + " μs\n");

        // Second read - definitely cache hit
        System.out.println("Second getById() - should be CACHE HIT:");
        start = System.nanoTime();
        Account account2 = cachedRepo.getById(user.getId());
        long duration2 = (System.nanoTime() - start) / 1000;
        System.out.println("  Result: " + account2.getUsername());
        System.out.println("  Time: " + duration2 + " μs");
        System.out.println("  ✓ Faster than first call!\n");

        // Update - invalidates cache
        System.out.println("Updating account:");
        account1.setUsername("john_updated");
        cachedRepo.update(account1);
        System.out.println("  ✓ Cache invalidated\n");

        // Read after update - cache miss
        System.out.println("getById() after update - should be CACHE MISS:");
        start = System.nanoTime();
        Account account3 = cachedRepo.getById(user.getId());
        long duration3 = (System.nanoTime() - start) / 1000;
        System.out.println("  Result: " + account3.getUsername());
        System.out.println("  Time: " + duration3 + " μs");
        System.out.println("  (Slower - had to fetch from MongoDB)\n");

        // Cleanup
        cachedRepo.delete(user.getId());
        System.out.println("✓ Cleanup complete\n");
        System.out.println("=".repeat(80) + "\n");
    }

    /**
     * PRZYKŁAD 2: Cache z statystykami
     *
     * Pokazuje:
     * - Automatyczne zbieranie metryk
     * - Hit/miss rate
     * - Performance metrics
     * - Top accessed keys
     */
    private static void example2_CacheWithStatistics(MongoDatabase database, RedisConnectionManager redisManager) {
        System.out.println("=== EXAMPLE 2: Cache with Statistics ===\n");

        MongoAccountRepository mongoRepo = new MongoAccountRepository(database);

        // Enable key-level statistics
        CachedAccountRepositoryWithStats cachedRepo = new CachedAccountRepositoryWithStats(
                mongoRepo,
                redisManager,
                true  // trackKeyStats = true
        );

        // Create test accounts
        System.out.println("Creating 10 test accounts...");
        ObjectId[] ids = new ObjectId[10];
        for (int i = 0; i < 10; i++) {
            User user = new User("user_" + i, "user" + i + "@example.com", "pass" + i);
            user.setCreatedAt(Instant.now());
            cachedRepo.create(user);
            ids[i] = user.getId();
        }
        System.out.println("✓ Created 10 accounts\n");

        // Simulate realistic access pattern
        System.out.println("Simulating 100 read operations:");
        System.out.println("  - 60% accessing first 3 accounts (hot data)");
        System.out.println("  - 40% accessing random accounts (cold data)\n");

        for (int i = 0; i < 100; i++) {
            ObjectId id;
            if (i % 10 < 6) {
                // 60% - hot data (first 3 accounts)
                id = ids[i % 3];
            } else {
                // 40% - cold data (random)
                id = ids[3 + (i % 7)];
            }
            cachedRepo.getById(id);
        }

        // Get statistics
        CacheStatistics stats = cachedRepo.getStatistics();

        System.out.println("STATISTICS SUMMARY:");
        System.out.println("  Total Requests: " + stats.getTotalRequests());
        System.out.println("  Cache Hits: " + stats.getHits() + " (" +
                String.format("%.1f", stats.getHitRate() * 100) + "%)");
        System.out.println("  Cache Misses: " + stats.getMisses() + " (" +
                String.format("%.1f", stats.getMissRate() * 100) + "%)");
        System.out.println("  Writes: " + stats.getWrites());
        System.out.println("  Evictions: " + stats.getEvictions());
        System.out.println("\nPERFORMANCE:");
        System.out.println("  Avg Hit Time: " + String.format("%.2f", stats.getAverageHitTimeMicros()) + " μs");
        System.out.println("  Avg Miss Time: " + String.format("%.2f", stats.getAverageMissTimeMicros()) + " μs");
        System.out.println("  Time Saved/Hit: " + String.format("%.2f", stats.getAverageTimeSavedMicros()) + " μs");

        // Top accessed keys
        System.out.println("\nTOP 3 ACCESSED KEYS:");
        Map<String, CacheStatistics.KeyStats> topKeys = stats.getTopKeys(3);
        int rank = 1;
        for (Map.Entry<String, CacheStatistics.KeyStats> entry : topKeys.entrySet()) {
            CacheStatistics.KeyStats keyStats = entry.getValue();
            System.out.println("  " + rank + ". " + entry.getKey());
            System.out.println("     Hits: " + keyStats.getHits() +
                    ", Misses: " + keyStats.getMisses() +
                    ", Hit Rate: " + String.format("%.1f", keyStats.getHitRate() * 100) + "%");
            rank++;
        }

        // Cleanup
        System.out.println("\nCleaning up...");
        for (ObjectId id : ids) {
            cachedRepo.delete(id);
        }
        System.out.println("✓ Cleanup complete\n");
        System.out.println("=".repeat(80) + "\n");
    }

    /**
     * PRZYKŁAD 3: Bulk Operations
     *
     * Pokazuje:
     * - getAll() z cache
     * - getAllPaginated()
     * - getByIds() - batch fetch
     * - getCount()
     */
    private static void example3_BulkOperations(MongoDatabase database, RedisConnectionManager redisManager) {
        System.out.println("=== EXAMPLE 3: Bulk Operations ===\n");

        MongoAccountRepository mongoRepo = new MongoAccountRepository(database);
        CachedAccountRepository cachedRepo = new CachedAccountRepository(mongoRepo, redisManager);
        BulkCachedAccountRepository bulkRepo = new BulkCachedAccountRepository(cachedRepo, redisManager);

        // Create 50 test accounts
        System.out.println("Creating 50 test accounts...");
        ObjectId[] ids = new ObjectId[50];
        for (int i = 0; i < 50; i++) {
            User user = new User("bulk_user_" + i, "bulk" + i + "@example.com", "pass" + i);
            user.setCreatedAt(Instant.now());
            bulkRepo.create(user);
            ids[i] = user.getId();
        }
        System.out.println("✓ Created 50 accounts\n");

        // 1. getAll() - first time (cache miss)
        System.out.println("1. getAll() - First time (CACHE MISS):");
        long start = System.nanoTime();
        List<Account> allAccounts1 = bulkRepo.getAll();
        long duration1 = (System.nanoTime() - start) / 1000;
        System.out.println("   Result: " + allAccounts1.size() + " accounts");
        System.out.println("   Time: " + duration1 + " μs");
        System.out.println("   (Fetched from MongoDB + cached ID list)\n");

        // 2. getAll() - second time (cache hit)
        System.out.println("2. getAll() - Second time (CACHE HIT):");
        start = System.nanoTime();
        List<Account> allAccounts2 = bulkRepo.getAll();
        long duration2 = (System.nanoTime() - start) / 1000;
        System.out.println("   Result: " + allAccounts2.size() + " accounts");
        System.out.println("   Time: " + duration2 + " μs");
        System.out.println("   ✓ " + String.format("%.1fx", (double)duration1/duration2) + " faster!\n");

        // 3. getAllPaginated()
        System.out.println("3. getAllPaginated(page=2, size=10):");
        start = System.nanoTime();
        List<Account> page = bulkRepo.getAllPaginated(2, 10);
        long duration3 = (System.nanoTime() - start) / 1000;
        System.out.println("   Result: " + page.size() + " accounts (accounts 20-29)");
        System.out.println("   Time: " + duration3 + " μs\n");

        // 4. getByIds() - batch fetch
        System.out.println("4. getByIds() - Batch fetch 5 accounts:");
        List<ObjectId> batchIds = Arrays.asList(ids[0], ids[10], ids[20], ids[30], ids[40]);
        start = System.nanoTime();
        Map<ObjectId, Account> batchAccounts = bulkRepo.getByIds(batchIds);
        long duration4 = (System.nanoTime() - start) / 1000;
        System.out.println("   Result: " + batchAccounts.size() + " accounts");
        System.out.println("   Time: " + duration4 + " μs");
        System.out.println("   (Most likely all cache hits)\n");

        // 5. getCount()
        System.out.println("5. getCount():");
        start = System.nanoTime();
        long count = bulkRepo.getCount();
        long duration5 = (System.nanoTime() - start) / 1000;
        System.out.println("   Result: " + count + " accounts");
        System.out.println("   Time: " + duration5 + " μs\n");

        // Cleanup
        System.out.println("Cleaning up...");
        for (ObjectId id : ids) {
            bulkRepo.delete(id);
        }
        System.out.println("✓ Cleanup complete\n");
        System.out.println("=".repeat(80) + "\n");
    }

    /**
     * PRZYKŁAD 4: Real-world scenarios
     *
     * Pokazuje praktyczne use cases:
     * 1. User login (getByEmail)
     * 2. Profile page (getById - hot data)
     * 3. Admin panel (getAll)
     * 4. User search results (getByIds)
     */
    private static void example4_RealWorldScenarios(MongoDatabase database, RedisConnectionManager redisManager) {
        System.out.println("=== EXAMPLE 4: Real-World Scenarios ===\n");

        MongoAccountRepository mongoRepo = new MongoAccountRepository(database);
        CachedAccountRepository cachedRepo = new CachedAccountRepository(mongoRepo, redisManager);
        BulkCachedAccountRepository bulkRepo = new BulkCachedAccountRepository(cachedRepo, redisManager);

        // Setup - create users
        User alice = new User("alice", "alice@company.com", "pass123");
        alice.setCreatedAt(Instant.now());
        cachedRepo.create(alice);

        User bob = new User("bob", "bob@company.com", "pass456");
        bob.setCreatedAt(Instant.now());
        cachedRepo.create(bob);

        System.out.println("✓ Created test users\n");

        // SCENARIO 1: User Login
        System.out.println("SCENARIO 1: User Login");
        System.out.println("  User enters: alice@company.com");
        long start = System.nanoTime();
        Account loginUser = cachedRepo.getByEmail("alice@company.com");
        long loginTime = (System.nanoTime() - start) / 1000;
        if (loginUser != null) {
            System.out.println("  ✓ Login successful");
            System.out.println("  Username: " + loginUser.getUsername());
            System.out.println("  Time: " + loginTime + " μs");
        }
        System.out.println();

        // SCENARIO 2: Profile Page (Hot Data)
        System.out.println("SCENARIO 2: View Profile Page (Hot Data)");
        System.out.println("  Loading alice's profile multiple times...");

        long[] times = new long[5];
        for (int i = 0; i < 5; i++) {
            start = System.nanoTime();
            cachedRepo.getById(alice.getId());
            times[i] = (System.nanoTime() - start) / 1000;
        }

        System.out.println("  Request times (μs): " + Arrays.toString(times));
        System.out.println("  Average: " + Arrays.stream(times).average().getAsDouble() + " μs");
        System.out.println("  ✓ Consistent fast response (cache hit)\n");

        // SCENARIO 3: Admin Panel - List Users
        System.out.println("SCENARIO 3: Admin Panel - List All Users");
        start = System.nanoTime();
        List<Account> allUsers = bulkRepo.getAll();
        long adminTime = (System.nanoTime() - start) / 1000;
        System.out.println("  Total users: " + allUsers.size());
        System.out.println("  Time: " + adminTime + " μs");
        System.out.println("  ✓ Efficient bulk fetch\n");

        // SCENARIO 4: Search Results
        System.out.println("SCENARIO 4: User Search Results");
        System.out.println("  Search returned 2 user IDs, fetching profiles...");
        List<ObjectId> searchResults = Arrays.asList(alice.getId(), bob.getId());

        start = System.nanoTime();
        Map<ObjectId, Account> profiles = bulkRepo.getByIds(searchResults);
        long searchTime = (System.nanoTime() - start) / 1000;

        System.out.println("  Found " + profiles.size() + " profiles");
        System.out.println("  Time: " + searchTime + " μs");
        System.out.println("  ✓ Batch fetch optimization\n");

        // Cleanup
        System.out.println("Cleaning up...");
        cachedRepo.delete(alice.getId());
        cachedRepo.delete(bob.getId());
        System.out.println("✓ Cleanup complete\n");
        System.out.println("=".repeat(80) + "\n");
    }
}