package org.example;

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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Demonstration of enhanced cache features:
 * 1. Cache Statistics (hit rate, miss rate, performance metrics)
 * 2. Bulk Operations Caching (getAll, pagination, batch fetch)
 * 3. Performance comparison (cache vs no-cache)
 */
public class CacheFeaturesDemo {

    public static void main(String[] args) {
        System.out.println("=" .repeat(100));
        System.out.println("ENHANCED CACHE FEATURES DEMONSTRATION");
        System.out.println("=".repeat(100));

        // Initialize connections
        MongoDBConnectionManager mongoManager = MongoDBConnectionManager.getInstance();
        MongoDatabase database = mongoManager.getDatabase();
        RedisConnectionManager redisManager = RedisConnectionManager.getInstance();

        // Create repositories
        MongoAccountRepository mongoRepo = new MongoAccountRepository(database);
        CachedAccountRepository cachedRepo = new CachedAccountRepository(mongoRepo, redisManager);

        try {
            // Demo 1: Cache Statistics
            System.out.println("\n" + "=".repeat(100));
            System.out.println("DEMO 1: CACHE STATISTICS");
            System.out.println("=".repeat(100));
            demoCacheStatistics(mongoRepo, redisManager);

            // Demo 2: Bulk Operations
            System.out.println("\n" + "=".repeat(100));
            System.out.println("DEMO 2: BULK OPERATIONS CACHING");
            System.out.println("=".repeat(100));
            demoBulkOperations(cachedRepo, redisManager);

            // Demo 3: Performance Comparison
            System.out.println("\n" + "=".repeat(100));
            System.out.println("DEMO 3: PERFORMANCE COMPARISON");
            System.out.println("=".repeat(100));
            demoPerformanceComparison(mongoRepo, cachedRepo);

        } finally {
            // Cleanup
            MongoDBConnectionManager.resetInstance();
            RedisConnectionManager.resetInstance();
        }
    }

    /**
     * Demo 1: Show cache statistics tracking
     */
    private static void demoCacheStatistics(MongoAccountRepository mongoRepo,
                                            RedisConnectionManager redisManager) {
        System.out.println("\nCreating repository with statistics tracking...");
        CachedAccountRepositoryWithStats statsRepo =
                new CachedAccountRepositoryWithStats(mongoRepo, redisManager, true);

        // Create test data
        System.out.println("Creating 100 test accounts...");
        List<ObjectId> accountIds = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            User user = new User("stats_user_" + i, "stats" + i + "@test.com", "pass123");
            user.setCreatedAt(Instant.now());
            statsRepo.create(user);
            accountIds.add(user.getId());
        }

        System.out.println("\nPerforming mixed cache operations...");

        // Simulate realistic access patterns
        // 1. Popular items accessed frequently (80% of requests to 20% of data)
        int popularCount = accountIds.size() / 5; // Top 20%

        for (int i = 0; i < 500; i++) {
            if (i < 400) {
                // 80% of requests to popular items
                int index = i % popularCount;
                statsRepo.getById(accountIds.get(index));
            } else {
                // 20% of requests to less popular items
                int index = popularCount + (i % (accountIds.size() - popularCount));
                statsRepo.getById(accountIds.get(index));
            }

            // Some email lookups
            if (i % 10 == 0) {
                statsRepo.getByEmail("stats" + (i % 100) + "@test.com");
            }
        }

        System.out.println("\n" + "-".repeat(100));
        System.out.println("CACHE STATISTICS REPORT:");
        System.out.println("-".repeat(100));
        statsRepo.logStatistics();

        CacheStatistics stats = statsRepo.getStatistics();
        System.out.println("\nKey Insights:");
        System.out.printf("- Cache Hit Rate: %.2f%% (expected >80%% for this access pattern)%n",
                stats.getHitRate() * 100);
        System.out.printf("- Average time saved per hit: %.2f μs%n",
                stats.getAverageTimeSavedMicros());
        System.out.printf("- Total time saved: %.2f ms%n",
                (stats.getHits() * stats.getAverageTimeSavedMicros()) / 1000);

        // Cleanup
        System.out.println("\nCleaning up test data...");
        for (ObjectId id : accountIds) {
            statsRepo.delete(id);
        }
    }

    /**
     * Demo 2: Show bulk operations caching
     */
    private static void demoBulkOperations(CachedAccountRepository cachedRepo,
                                           RedisConnectionManager redisManager) {
        BulkCachedAccountRepository bulkRepo =
                new BulkCachedAccountRepository(cachedRepo, redisManager);

        // Create test data
        System.out.println("\nCreating 500 test accounts...");
        List<ObjectId> accountIds = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            User user = new User("bulk_user_" + i, "bulk" + i + "@test.com", "pass123");
            user.setCreatedAt(Instant.now());
            bulkRepo.create(user);
            accountIds.add(user.getId());

            if ((i + 1) % 100 == 0) {
                System.out.println("  Created " + (i + 1) + " accounts...");
            }
        }

        System.out.println("\n" + "-".repeat(100));
        System.out.println("TEST 1: getAll() with bulk caching");
        System.out.println("-".repeat(100));

        // First call - cache miss
        long start = System.nanoTime();
        List<Account> allAccounts1 = bulkRepo.getAll();
        long duration1 = (System.nanoTime() - start) / 1_000_000;
        System.out.printf("First call (CACHE MISS): %d accounts in %d ms%n",
                allAccounts1.size(), duration1);

        // Second call - cache hit
        start = System.nanoTime();
        List<Account> allAccounts2 = bulkRepo.getAll();
        long duration2 = (System.nanoTime() - start) / 1_000_000;
        System.out.printf("Second call (CACHE HIT): %d accounts in %d ms%n",
                allAccounts2.size(), duration2);
        System.out.printf("Speedup: %.1fx faster%n", (double) duration1 / duration2);

        System.out.println("\n" + "-".repeat(100));
        System.out.println("TEST 2: Paginated queries");
        System.out.println("-".repeat(100));

        int pageSize = 50;
        for (int page = 0; page < 3; page++) {
            start = System.nanoTime();
            List<Account> pageAccounts = bulkRepo.getAllPaginated(page, pageSize);
            long pageDuration = (System.nanoTime() - start) / 1_000;
            System.out.printf("Page %d: %d accounts in %d μs%n",
                    page, pageAccounts.size(), pageDuration);
        }

        System.out.println("\n" + "-".repeat(100));
        System.out.println("TEST 3: Batch fetch by IDs");
        System.out.println("-".repeat(100));

        // Fetch random 50 accounts
        List<ObjectId> batchIds = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            batchIds.add(accountIds.get(i * 10)); // Every 10th account
        }

        start = System.nanoTime();
        Map<ObjectId, Account> batchResults = bulkRepo.getByIds(batchIds);
        long batchDuration = (System.nanoTime() - start) / 1_000;
        System.out.printf("Batch fetch of %d accounts: %d found in %d μs%n",
                batchIds.size(), batchResults.size(), batchDuration);

        System.out.println("\n" + "-".repeat(100));
        System.out.println("TEST 4: Count with caching");
        System.out.println("-".repeat(100));

        start = System.nanoTime();
        long count1 = bulkRepo.getCount();
        long countDuration1 = (System.nanoTime() - start) / 1_000;
        System.out.printf("First count (MISS): %d accounts in %d μs%n", count1, countDuration1);

        start = System.nanoTime();
        long count2 = bulkRepo.getCount();
        long countDuration2 = (System.nanoTime() - start) / 1_000;
        System.out.printf("Second count (HIT): %d accounts in %d μs%n", count2, countDuration2);
        System.out.printf("Speedup: %.1fx faster%n", (double) countDuration1 / countDuration2);

        // Cleanup
        System.out.println("\nCleaning up test data...");
        for (ObjectId id : accountIds) {
            bulkRepo.delete(id);
        }
    }

    /**
     * Demo 3: Performance comparison cache vs no-cache
     */
    private static void demoPerformanceComparison(MongoAccountRepository mongoRepo,
                                                  CachedAccountRepository cachedRepo) {
        // Create test data
        System.out.println("\nCreating 1000 test accounts...");
        List<ObjectId> accountIds = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            User user = new User("perf_user_" + i, "perf" + i + "@test.com", "pass123");
            user.setCreatedAt(Instant.now());
            mongoRepo.create(user);
            accountIds.add(user.getId());

            if ((i + 1) % 250 == 0) {
                System.out.println("  Created " + (i + 1) + " accounts...");
            }
        }

        // Warm up cache for some accounts
        System.out.println("\nWarming cache with first 200 accounts...");
        for (int i = 0; i < 200; i++) {
            cachedRepo.getById(accountIds.get(i));
        }

        System.out.println("\n" + "-".repeat(100));
        System.out.println("PERFORMANCE TEST: 1000 sequential reads");
        System.out.println("-".repeat(100));

        // Test MongoDB direct
        long start = System.nanoTime();
        for (ObjectId id : accountIds) {
            mongoRepo.getById(id);
        }
        long mongoDuration = (System.nanoTime() - start) / 1_000_000;

        // Test with cache
        start = System.nanoTime();
        for (ObjectId id : accountIds) {
            cachedRepo.getById(id);
        }
        long cacheDuration = (System.nanoTime() - start) / 1_000_000;

        System.out.printf("%nMongoDB Direct: %d ms (avg: %.2f μs per read)%n",
                mongoDuration, mongoDuration * 1000.0 / accountIds.size());
        System.out.printf("With Cache:     %d ms (avg: %.2f μs per read)%n",
                cacheDuration, cacheDuration * 1000.0 / accountIds.size());
        System.out.printf("Speedup:        %.2fx faster%n", (double) mongoDuration / cacheDuration);
        System.out.printf("Time Saved:     %d ms (%.1f%% improvement)%n",
                mongoDuration - cacheDuration,
                ((double) (mongoDuration - cacheDuration) / mongoDuration) * 100);

        // Test hot data (cached items)
        System.out.println("\n" + "-".repeat(100));
        System.out.println("PERFORMANCE TEST: 1000 reads of HOT data (first 200 accounts, cached)");
        System.out.println("-".repeat(100));

        List<ObjectId> hotData = accountIds.subList(0, 200);

        start = System.nanoTime();
        for (int i = 0; i < 1000; i++) {
            mongoRepo.getById(hotData.get(i % hotData.size()));
        }
        long mongoHotDuration = (System.nanoTime() - start) / 1_000_000;

        start = System.nanoTime();
        for (int i = 0; i < 1000; i++) {
            cachedRepo.getById(hotData.get(i % hotData.size()));
        }
        long cacheHotDuration = (System.nanoTime() - start) / 1_000_000;

        System.out.printf("%nMongoDB Direct: %d ms (avg: %.2f μs per read)%n",
                mongoHotDuration, mongoHotDuration * 1000.0 / 1000);
        System.out.printf("With Cache:     %d ms (avg: %.2f μs per read)%n",
                cacheHotDuration, cacheHotDuration * 1000.0 / 1000);
        System.out.printf("Speedup:        %.2fx faster%n", (double) mongoHotDuration / cacheHotDuration);
        System.out.printf("Time Saved:     %d ms (%.1f%% improvement)%n",
                mongoHotDuration - cacheHotDuration,
                ((double) (mongoHotDuration - cacheHotDuration) / mongoHotDuration) * 100);

        // Cleanup
        System.out.println("\nCleaning up test data...");
        for (ObjectId id : accountIds) {
            mongoRepo.delete(id);
        }

        System.out.println("\n" + "=".repeat(100));
        System.out.println("DEMO COMPLETED");
        System.out.println("=".repeat(100));
    }
}