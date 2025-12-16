package org.example.Cache;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.ConcurrentHashMap;
import java.time.Instant;
import java.util.Map;

/**
 * Thread-safe cache statistics tracker
 * Collects metrics about cache performance: hits, misses, evictions, etc.
 */
public class CacheStatistics {
    private static final Logger logger = LoggerFactory.getLogger(CacheStatistics.class);

    private final String cacheName;
    private final AtomicLong hits = new AtomicLong(0);
    private final AtomicLong misses = new AtomicLong(0);
    private final AtomicLong writes = new AtomicLong(0);
    private final AtomicLong evictions = new AtomicLong(0);
    private final AtomicLong errors = new AtomicLong(0);
    private final Instant startTime;

    // Per-operation timing (in nanoseconds)
    private final AtomicLong totalHitTime = new AtomicLong(0);
    private final AtomicLong totalMissTime = new AtomicLong(0);

    // Key-level statistics (optional, can be disabled for performance)
    private final boolean trackKeyStats;
    private final ConcurrentHashMap<String, KeyStats> keyStatistics;

    public CacheStatistics(String cacheName) {
        this(cacheName, false);
    }

    public CacheStatistics(String cacheName, boolean trackKeyStats) {
        this.cacheName = cacheName;
        this.startTime = Instant.now();
        this.trackKeyStats = trackKeyStats;
        this.keyStatistics = trackKeyStats ? new ConcurrentHashMap<>() : null;
    }

    /**
     * Record a cache hit
     * @param key The cache key that was hit
     * @param timeNanos Time taken to retrieve from cache (in nanoseconds)
     */
    public void recordHit(String key, long timeNanos) {
        hits.incrementAndGet();
        totalHitTime.addAndGet(timeNanos);

        if (trackKeyStats && key != null) {
            keyStatistics.computeIfAbsent(key, k -> new KeyStats()).recordHit();
        }
    }

    /**
     * Record a cache miss (had to fetch from database)
     * @param key The cache key that was missed
     * @param timeNanos Time taken to retrieve from database (in nanoseconds)
     */
    public void recordMiss(String key, long timeNanos) {
        misses.incrementAndGet();
        totalMissTime.addAndGet(timeNanos);

        if (trackKeyStats && key != null) {
            keyStatistics.computeIfAbsent(key, k -> new KeyStats()).recordMiss();
        }
    }

    /**
     * Record a cache write operation
     */
    public void recordWrite(String key) {
        writes.incrementAndGet();

        if (trackKeyStats && key != null) {
            keyStatistics.computeIfAbsent(key, k -> new KeyStats()).recordWrite();
        }
    }

    /**
     * Record a cache eviction (invalidation)
     */
    public void recordEviction(String key) {
        evictions.incrementAndGet();

        if (trackKeyStats && key != null) {
            keyStatistics.computeIfAbsent(key, k -> new KeyStats()).recordEviction();
        }
    }

    /**
     * Record a cache error (Redis failure, serialization error, etc.)
     */
    public void recordError() {
        errors.incrementAndGet();
    }

    /**
     * Get total number of cache requests
     */
    public long getTotalRequests() {
        return hits.get() + misses.get();
    }

    /**
     * Get cache hit rate (0.0 to 1.0)
     */
    public double getHitRate() {
        long total = getTotalRequests();
        return total == 0 ? 0.0 : (double) hits.get() / total;
    }

    /**
     * Get cache miss rate (0.0 to 1.0)
     */
    public double getMissRate() {
        long total = getTotalRequests();
        return total == 0 ? 0.0 : (double) misses.get() / total;
    }

    /**
     * Get average cache hit time in microseconds
     */
    public double getAverageHitTimeMicros() {
        long hitCount = hits.get();
        return hitCount == 0 ? 0.0 : totalHitTime.get() / (double) hitCount / 1000.0;
    }

    /**
     * Get average cache miss time in microseconds
     */
    public double getAverageMissTimeMicros() {
        long missCount = misses.get();
        return missCount == 0 ? 0.0 : totalMissTime.get() / (double) missCount / 1000.0;
    }

    /**
     * Calculate average time saved per hit (compared to miss)
     */
    public double getAverageTimeSavedMicros() {
        return getAverageMissTimeMicros() - getAverageHitTimeMicros();
    }

    /**
     * Get statistics for a specific key
     */
    public KeyStats getKeyStats(String key) {
        return trackKeyStats ? keyStatistics.get(key) : null;
    }

    /**
     * Get top N most accessed keys
     */
    public Map<String, KeyStats> getTopKeys(int n) {
        if (!trackKeyStats) {
            return Map.of();
        }

        return keyStatistics.entrySet().stream()
                .sorted((e1, e2) -> Long.compare(
                        e2.getValue().getTotalAccesses(),
                        e1.getValue().getTotalAccesses()
                ))
                .limit(n)
                .collect(java.util.stream.Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (e1, e2) -> e1,
                        java.util.LinkedHashMap::new
                ));
    }

    /**
     * Reset all statistics
     */
    public void reset() {
        hits.set(0);
        misses.set(0);
        writes.set(0);
        evictions.set(0);
        errors.set(0);
        totalHitTime.set(0);
        totalMissTime.set(0);

        if (trackKeyStats) {
            keyStatistics.clear();
        }

        logger.info("Cache statistics reset for: {}", cacheName);
    }

    /**
     * Generate a formatted report
     */
    public String getReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("\n").append("=".repeat(80)).append("\n");
        sb.append("CACHE STATISTICS: ").append(cacheName).append("\n");
        sb.append("=".repeat(80)).append("\n");

        long total = getTotalRequests();
        sb.append(String.format("Total Requests:     %,10d%n", total));
        sb.append(String.format("Cache Hits:         %,10d  (%.2f%%)%n", hits.get(), getHitRate() * 100));
        sb.append(String.format("Cache Misses:       %,10d  (%.2f%%)%n", misses.get(), getMissRate() * 100));
        sb.append(String.format("Cache Writes:       %,10d%n", writes.get()));
        sb.append(String.format("Cache Evictions:    %,10d%n", evictions.get()));
        sb.append(String.format("Cache Errors:       %,10d%n", errors.get()));

        sb.append("\nPerformance:\n");
        sb.append(String.format("Avg Hit Time:       %8.2f μs%n", getAverageHitTimeMicros()));
        sb.append(String.format("Avg Miss Time:      %8.2f μs%n", getAverageMissTimeMicros()));
        sb.append(String.format("Time Saved/Hit:     %8.2f μs%n", getAverageTimeSavedMicros()));

        if (total > 0) {
            double totalTimeSavedMs = (hits.get() * getAverageTimeSavedMicros()) / 1000.0;
            sb.append(String.format("Total Time Saved:   %8.2f ms%n", totalTimeSavedMs));
        }

        long uptimeSeconds = java.time.Duration.between(startTime, Instant.now()).getSeconds();
        sb.append(String.format("%nUptime:             %d seconds%n", uptimeSeconds));

        if (trackKeyStats && !keyStatistics.isEmpty()) {
            sb.append("\nTop 10 Most Accessed Keys:\n");
            sb.append("-".repeat(80)).append("\n");
            int i = 1;
            for (Map.Entry<String, KeyStats> entry : getTopKeys(10).entrySet()) {
                KeyStats stats = entry.getValue();
                sb.append(String.format("%2d. %s%n", i++, entry.getKey()));
                sb.append(String.format("    Hits: %d, Misses: %d, Hit Rate: %.2f%%%n",
                        stats.getHits(), stats.getMisses(), stats.getHitRate() * 100));
            }
        }

        sb.append("=".repeat(80)).append("\n");
        return sb.toString();
    }

    /**
     * Log current statistics
     */
    public void logReport() {
        logger.info(getReport());
    }

    // Getters
    public long getHits() { return hits.get(); }
    public long getMisses() { return misses.get(); }
    public long getWrites() { return writes.get(); }
    public long getEvictions() { return evictions.get(); }
    public long getErrors() { return errors.get(); }
    public String getCacheName() { return cacheName; }
    public Instant getStartTime() { return startTime; }

    /**
     * Statistics for individual cache keys
     */
    public static class KeyStats {
        private final AtomicLong hits = new AtomicLong(0);
        private final AtomicLong misses = new AtomicLong(0);
        private final AtomicLong writes = new AtomicLong(0);
        private final AtomicLong evictions = new AtomicLong(0);

        void recordHit() { hits.incrementAndGet(); }
        void recordMiss() { misses.incrementAndGet(); }
        void recordWrite() { writes.incrementAndGet(); }
        void recordEviction() { evictions.incrementAndGet(); }

        public long getHits() { return hits.get(); }
        public long getMisses() { return misses.get(); }
        public long getWrites() { return writes.get(); }
        public long getEvictions() { return evictions.get(); }

        public long getTotalAccesses() {
            return hits.get() + misses.get();
        }

        public double getHitRate() {
            long total = getTotalAccesses();
            return total == 0 ? 0.0 : (double) hits.get() / total;
        }
    }
}