# Cassandra Configuration Decisions

## Replication Strategy

### Choice: NetworkTopologyStrategy with RF=3

**Configuration:**
```cql
CREATE KEYSPACE sns WITH replication = {
    'class': 'NetworkTopologyStrategy',
    'dc1': 3
};
```

**Rationale:**

1. **NetworkTopologyStrategy** is recommended for production environments, even with a single datacenter, because:
   - It provides a clear upgrade path to multi-datacenter deployments
   - It is rack-aware and can distribute replicas across different racks
   - It allows specifying replication factor per datacenter

2. **Replication Factor of 3** ensures:
   - Data is stored on all 3 nodes in the cluster
   - Tolerance of 1 node failure while maintaining QUORUM reads/writes
   - Good balance between storage overhead and fault tolerance
   - Industry standard recommendation for production clusters

**Alternative Considered:**
- **SimpleStrategy**: Simpler configuration but not recommended as it:
  - Doesn't account for rack/datacenter topology
  - Makes it harder to scale to multiple datacenters later
  - Doesn't provide rack-awareness

---

## Consistency Levels

### Read Operations: LOCAL_QUORUM

**Configuration:**
```java
DriverConfigLoader.programmaticBuilder()
    .withString(DefaultDriverOption.REQUEST_CONSISTENCY, "LOCAL_QUORUM")
```

**Rationale:**
- Ensures strong consistency by requiring a majority of replicas to respond
- With RF=3, requires 2 out of 3 replicas to respond
- Provides read-your-own-writes guarantee when combined with LOCAL_QUORUM writes
- Suitable for user-facing queries where stale data would be problematic

### Write Operations: LOCAL_QUORUM

**Rationale:**
- Ensures write is persisted to a majority of replicas before acknowledgment
- With RF=3, requires acknowledgment from 2 out of 3 nodes
- Provides durability guarantee - data survives single node failure
- Combined with LOCAL_QUORUM reads, provides strong consistency (R + W > N)

### Serial Consistency: LOCAL_SERIAL

**Configuration:**
```java
.withString(DefaultDriverOption.REQUEST_SERIAL_CONSISTENCY, "LOCAL_SERIAL")
```

**Rationale:**
- Used for lightweight transactions (LWT) / conditional operations
- Ensures linearizable consistency for compare-and-set operations
- LOCAL variant provides better latency for single-datacenter deployments

---

## Consistency Level Trade-offs

| Consistency Level | Availability | Latency | Use Case |
|-------------------|-------------|---------|----------|
| ONE | Highest | Lowest | Non-critical reads, analytics |
| QUORUM/LOCAL_QUORUM | Medium | Medium | Most operations (chosen) |
| ALL | Lowest | Highest | Rare - when data integrity is critical |

### Why LOCAL_QUORUM over QUORUM?

- **LOCAL_QUORUM**: Only considers replicas in the local datacenter
- **QUORUM**: Considers replicas across all datacenters

For a single-datacenter deployment, both behave identically. We use LOCAL_QUORUM for:
1. Future-proofing for multi-datacenter expansion
2. Explicit documentation of datacenter scope
3. Faster failover if global consistency isn't required

---

## Consistency Guarantees

With our configuration (RF=3, LOCAL_QUORUM for reads and writes):

```
Read replicas (R) = 2
Write replicas (W) = 2
Replication factor (N) = 3

R + W > N  →  2 + 2 > 3  →  4 > 3  ✓
```

This guarantees:
- **Strong consistency**: Every read returns the most recent write
- **Linearizability**: Operations appear to happen in a total order
- **Read-your-own-writes**: A process always sees its own writes

---

## Failure Tolerance

| Scenario | Reads | Writes | Data Durability |
|----------|-------|--------|-----------------|
| All 3 nodes healthy | ✓ | ✓ | All data replicated |
| 1 node down | ✓ | ✓ | All data accessible |
| 2 nodes down | ✗ | ✗ | Data preserved on remaining node |
| All 3 nodes down | ✗ | ✗ | Data preserved on disk |

---

## Performance Considerations

### Session Management
- Sessions are maintained for the lifetime of the application
- Connection pooling is handled internally by the DataStax driver
- Repository pattern wraps long-lived sessions

### Request Timeouts
```java
.withDuration(DefaultDriverOption.REQUEST_TIMEOUT, Duration.ofSeconds(10))
```

**Rationale:**
- 10 seconds allows for temporary network issues
- Long enough for complex queries
- Short enough to fail fast for unrecoverable errors

---

## Data Model Decisions

### Denormalization Over Snapshots
- All related data is written directly to each table (no references)
- Account, Board, Post creator data is duplicated in each relevant table
- Trade-off: Storage space for query performance

### Table-per-Query Pattern
- Multiple tables serve different query patterns:
  - `posts` - lookup by post ID
  - `posts_by_board` - posts within a board
  - `posts_by_creator` - posts by a specific user

### Partition Keys
- Chosen based on query patterns and data distribution
- Avoid hot partitions by distributing data evenly

---

## Recommendations for Production

1. **Monitoring**: Set up Cassandra metrics collection (JMX, Prometheus)
2. **Backup**: Implement regular snapshot backups
3. **Compaction**: Monitor and tune compaction strategy
4. **Repair**: Schedule regular repair operations
5. **Scaling**: Add nodes in multiples of 3 to maintain RF balance
