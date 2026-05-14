# SNS — NoSQL Training Project

A Social Networking Service (SNS) application built as an academic, hands-on training project for multiple NoSQL technologies. Each branch demonstrates a different database or messaging
system integrated with the same domain model, allowing direct comparison of implementation
patterns, query models, and performance characteristics.

---

## Table of Contents

1. [Overview](#overview)
2. [Learning Goals](#learning-goals)
3. [Project Structure](#project-structure)
4. [Domain Model / Application Concept](#domain-model--application-concept)
5. [Features](#features)
6. [Branch Overview](#branch-overview)
7. [Branch-by-Branch Documentation](#branch-by-branch-documentation)
   - [main](#main-branch)
   - [MongoDB](#mongodb-branch)
   - [Redis](#redis-branch)
   - [Cassandra](#cassandra-branch)
   - [Kafka](#kafka-branch)
8. [NoSQL Technologies Covered](#nosql-technologies-covered)
9. [Local Development Setup](#local-development-setup)
10. [Running with Docker Compose](#running-with-docker-compose)
11. [Running Benchmarks](#running-benchmarks)
12. [Configuration Notes](#configuration-notes)
13. [Data Model Notes](#data-model-notes)
14. [Serialization / Avro Notes](#serialization--avro-notes)


---

## Overview

SNS is a training application that models a basic social networking service: users can
create accounts, create boards (communities), write posts, leave comments, and react to
content. The backend is written in Java and the project is structured so that each branch
independently implements the persistence layer using a different NoSQL technology.

The project was split from a larger repository. The branches in this repository are:

| Branch       | Primary Technology         |
|--------------|----------------------------|
| `main`       | Initial skeleton (JPA/PostgreSQL baseline) |
| `MongoDB`    | MongoDB document store + Redis caching |
| `Redis`      | Redis (RedisJSON) as primary cache layer |
| `redis-test` | Redis as standalone repository (no MongoDB) |
| `Cassandra`  | Apache Cassandra (wide-column store) |
| `Kafka`      | Apache Kafka event streaming + MongoDB storage |

---

## Learning Goals

- Understand document-oriented storage with **MongoDB** (replica sets, schema validation,
  optimistic locking via `version` field).
- Use **Redis** as a caching layer on top of MongoDB (read-through/write-through cache,
  RedisJSON, Redis Sentinel for high availability).
- Use **Redis** directly as a primary data store (no SQL or MongoDB backing).
- Model data for **Cassandra**'s wide-column model: denormalised tables, partition keys,
  clustering columns, `table-per-query` pattern, consistency levels, and replication.
- Implement event-driven architecture with **Apache Kafka** (KRaft mode, Avro schemas,
  Confluent Schema Registry, idempotent consumers).
- Write **JMH microbenchmarks** to compare access patterns across implementations.
- Configure realistic **Docker Compose** environments with replica sets, clustering, and
  high-availability setups for each technology.

---

## Project Structure

The project follows a standard Maven layout. Each branch has its own `pom.xml`,
`docker-compose.yml`, and `src/` tree, so the structure below describes the layout
as it exists on the feature branches (not all paths exist on `main`).

```
.
├── pom.xml                          # Maven build file (dependencies vary per branch)
├── docker-compose.yml               # Docker Compose for the branch's infrastructure
├── src/
│   ├── main/
│   │   ├── avro/                    # Avro schema definitions (Kafka branch only)
│   │   │   ├── BoardCreated.avsc
│   │   │   └── PostCreated.avsc
│   │   ├── java/org/example/
│   │   │   ├── Application.java     # Entry point (MongoDB branch)
│   │   │   ├── Main.java            # Entry point (most branches)
│   │   │   ├── Cache/               # Redis cache helpers (MongoDB, Redis branches)
│   │   │   ├── Config/              # Connection managers and schema init
│   │   │   ├── Dao/                 # Cassandra DAO interfaces (Cassandra branch)
│   │   │   ├── Entities/            # Domain entity classes
│   │   │   ├── Kafka/               # Kafka producer/consumer services (Kafka branch)
│   │   │   ├── Mappers/             # Document <-> entity mappers
│   │   │   ├── Repositories/        # Repository implementations
│   │   │   └── Services/            # Business-logic service layer
│   │   └── resources/
│   │       ├── cassandra.properties # Cassandra connection config
│   │       ├── kafka.properties     # Kafka connection config
│   │       ├── logback.xml          # Logback logging config
│   │       ├── mongodb.properties   # MongoDB connection config
│   │       ├── redis.properties     # Redis connection config
│   │       ├── schema-validation.js # MongoDB JSON schema validation rules
│   │       └── schema.cql           # Cassandra CQL schema (Cassandra branch)
│   └── test/
│       ├── java/
│       │   ├── org/example/Benchmarks/   # JMH benchmark classes
│       │   └── ...                       # Integration and unit tests per branch
│       └── resources/
│           ├── logback-test.xml
│           ├── mongodb-test.properties
│           ├── redis-test.properties
│           └── kafka-test.properties
└── docs/
    └── CASSANDRA_CONFIGURATION.md   # Detailed Cassandra configuration guide (Cassandra branch)
```

---

## Domain Model / Application Concept

### Initial model (`main` — JPA/PostgreSQL)

The `main` branch contains a Hibernate/JPA-based skeleton using PostgreSQL as the backend.
Entities use standard JPA annotations:

- **Account** (abstract, `@Inheritance(SINGLE_TABLE)`) — base class for `User` and `Admin`
- **Board** — a community that an account can own or join
- **Post** — content created by an account within a board
- **Comment** — a reply on a post

Relationships use `@OneToMany`, `@ManyToMany`, and `@JoinTable`. The model is
intentionally normalised and relational.

### Evolved model (all feature branches)

Starting from commit `9c4c73a` ("Changed domain model to support MongoDB"), the model
was redesigned for a document-oriented store. Key changes:

- `Account.id` changes from `Long` (JPA auto-increment) to `ObjectId` (MongoDB BSON).
- Relationships are modelled by **embedding IDs** rather than joining tables.
- An `AccountSnapshot` / `BoardSnapshot` pattern is used to embed a denormalised copy of
  related data inside documents (avoids expensive cross-collection lookups).
- An integer `version` field provides optimistic concurrency control.

The resulting core entities are:

| Entity            | Key Fields |
|-------------------|-----------|
| `Account` (abstract) | `ObjectId id`, `username`, `email`, `password`, `createdAt`, `version`, `List<ObjectId> boardIds/postIds/commentIds` |
| `User`            | extends `Account` |
| `Admin`           | extends `Account` |
| `Board`           | `ObjectId id`, `name`, `AccountSnapshot owner`, `List<BoardMember> members`, `List<Post> posts`, `version` |
| `BoardMember`     | `AccountSnapshot`, `joinedAt` |
| `Post`            | `ObjectId id`, `content`, `AccountSnapshot creator`, `BoardSnapshot board`, `List<Comment> comments`, `List<Reaction> reactions`, `version` |
| `Comment`         | embedded or referenced depending on branch |
| `Reaction` / `ReactionType` | emoji-like reactions on posts/comments |
| `AccountSnapshot` | `id`, `username`, `email` — a frozen copy of account data |
| `BoardSnapshot`   | `id`, `name`, `AccountSnapshot owner` |
| `ConsumedMessage` | (Kafka branch only) tracks processed Kafka messages for idempotency |

---

## Features

- Account management (CRUD for users and admins)
- Board management (creation, membership)
- Post management (create, query by board, query by creator)
- Comment management
- Reactions on posts and comments
- MongoDB caching with Redis (read-through / write-through / bulk)
- Redis Sentinel high-availability setup
- JMH performance benchmarks (cache-hit/miss, bulk vs. single operations)
- Cassandra schema with denormalised access-pattern tables
- Kafka event publishing and consumption with Avro serialisation
- Confluent Schema Registry integration
- Testcontainers-based integration tests (Cassandra branch)

---

## Branch Overview

```
* f5a1081  (Kafka)      Avro schema
* 515b60b               Logback config
* d704b3c               Services & tests
* ceab7eb               Kafka data model and connection
| * 5554f9c  (Cassandra) Consistency level LOCAL_QUORUM in tests
| * b9c1015              logback-test.xml
| * 4954413              NTS, replication factor=3
| * 205037d              Tests
| * eb5a4b3              Cassandra refactorization
|/
| * 2caa4d3  (redis-test) Optimization with reading as JSON
| * ae4c43b               Repository & benchmark
|/
| * 3d7ec38  (Redis)   No partial updates in RedisJSON
| * 7a29691             JMH benchmark PureRedis
| * 98ed7dd             JMH benchmark
| * f6fcda3             Redis cache tests
| * c03226e             Redis cache with RedisJSON
| * 3ac01f3             Redis connection
|/
| * 4851a02  (MongoDB)  Config update
| * 8ac6f08              Extended cache benchmarks with data and cache statistics
| * 1579b95              Caching implementation and tests
|/
* 42e989f   Redis connect                  ← shared base (all branches)
* 1c59581   Enhanced model with smarter embedding and snapshots
* 6d7cda6   Model update
* d56a9b2   compose-update
* 9513a00   Db init
* e819a79   Mappers, validation, tests
* 9c4c73a   Changed domain model to support MongoDB
* f5dfa2f   (main) SNS app init            ← main branch tip
```

All five feature branches share a common base of seven commits (`9c4c73a`–`42e989f`).
These commits represent:

1. The redesign of the domain model for a document store (`9c4c73a`)
2. Mappers and initial validation (`e819a79`)
3. MongoDB database initialisation (`9513a00`)
4. Docker Compose update (`d56a9b2`)
5. Model refinement (`6d7cda6`)
6. Snapshot embedding patterns (`1c59581`)
7. Redis connection bootstrap (`42e989f`)

Each feature branch then adds its own technology-specific work on top of this shared base.

---

## Branch-by-Branch Documentation

### `main` branch

**Tip commit:** `f5dfa2f` — SNS app init

The `main` branch holds the original JPA/Hibernate skeleton of the SNS application.
It uses **PostgreSQL** as the database and maps the domain via standard JPA annotations.

**Key files:**
- `pom.xml` — Java 23, Hibernate 6.6, Jakarta Persistence 3.2, PostgreSQL driver 42.7.4,
  Log4j 2, JUnit Jupiter, Mockito
- `src/main/resources/hibernate.cfg.xml` — Hibernate configuration for PostgreSQL
- `src/test/resources/hibernate-test.cfg.xml` — Hibernate config for test database
- `src/test/java/AccountRepositoryTest.java` — JPA repository integration tests
- `src/test/java/BoardRepositoryTest.java`
- `src/test/java/PostRepositoryTest.java`
- `src/test/java/CommentRepositoryTest.java`

**Purpose:** Serves as the clean starting point from which all feature branches diverge.
Demonstrates the relational baseline before introducing NoSQL technologies.

---

### `MongoDB` branch

**Tip commit:** `4851a02` — Config update
**Notable commits:** `1579b95` (Caching implementation and tests), `8ac6f08` (Extended cache benchmarks)

The `MongoDB` branch implements the full SNS persistence layer using **MongoDB 8.0** with
a 3-node replica set and adds **Redis** as a caching tier on top of MongoDB.

**Technologies:**
- MongoDB `mongodb-driver-sync` 5.6.0, BSON 5.6.0
- Jedis 7.1.0 (Redis Java client)
- Jackson 2.20.0 (JSON serialisation)
- JMH 1.37 (benchmarking)
- Java 24

**Key source directories:**
- `src/main/java/org/example/Config/`
  - `MongoDBConnectionManager.java` — manages the MongoDB replica-set connection
  - `RedisConnectionManager.java` — manages Redis connection pool
  - `SchemaInitializer.java` — creates collections and applies JSON schema validation
- `src/main/java/org/example/Repositories/`
  - `MongoAccountRepository.java`, `MongoBoardRepository.java`, `MongoPostRepository.java`
  - `Cached/CachedAccountRepository.java` — read-through / write-through cache wrapping MongoDB
  - `Cached/BulkCachedAccountRepository.java` — bulk cache operations
  - `Cached/CachedAccountRepositoryWithStats.java` — cache with hit/miss statistics
- `src/main/java/org/example/Cache/`
  - `RedisSerializer.java`, `AccountTypeAdapter.java`, `ObjectIdDeserializer.java`
  - `CacheKeyBuilder.java` — structured Redis key naming
  - `CacheStatistics.java` — tracks hit/miss counts
  - `CacheWarmer.java` — pre-loads cache on startup
- `src/main/resources/schema-validation.js` — MongoDB JSON Schema document validation rules
- `src/main/resources/mongodb.properties`, `redis.properties`

**Tests (`src/test/java/`):**
- `MongoAccountRepositoryTest.java`, `MongoBoardRepositoryTest.java`, `MongoPostRepositoryTest.java`
- `DataConsistencyTest.java` — verifies data consistency across replica set
- `ReplicaSetFailoverTest.java` — verifies behaviour during node failures
- `SchemaValidationTest.java` — verifies MongoDB schema validation rules
- `org/example/Repositories/Cached/CachedAccountRepositoryTest.java` — cache tests

**Benchmarks (`src/test/java/org/example/Benchmarks/`):**
- `CacheBenchmark.java`, `EnhancedCacheBenchmark.java`, `ExtendedCacheBenchmark.java`
- `DataGenerator.java` — benchmark data factory
- `BenchmarkRunner.java` — JMH runner

**Docker Compose (`docker-compose.yml`):**
- 3-node MongoDB replica set (`mongo1:27017`, `mongo2:27018`, `mongo3:27019`) with
  automatic `rs0` initialisation via `mongoinit` container
- Redis master + 2 replicas (ports `6379`, `6380`, `6381`) with `redis-stack` image
  (includes RedisJSON, RediSearch)
- 3 Redis Sentinel instances (ports `26379`, `26380`, `26381`) — quorum = 2,
  `allkeys-lfu` eviction policy

**Configuration:**
- `mongodb.properties` — connection URI, database name, collection names
- `redis.properties` — host, port, password, pool size

---

### `Redis` branch

**Tip commit:** `3d7ec38` — No partial updates in RedisJSON
**Notable commits:** `3ac01f3` (Redis connection), `c03226e` (Redis cache with RedisJSON),
`98ed7dd`/`7a29691` (JMH benchmarks)

The `Redis` branch focuses on using **RedisJSON** as the primary caching mechanism for
MongoDB documents. It refines the cache architecture compared to the `MongoDB` branch by
introducing `RedisJsonOperations` — a dedicated class for reading and writing JSON documents
to Redis using the native JSON commands (`JSON.SET`, `JSON.GET`).

**Technologies:** Same as `MongoDB` branch. Java 24.

**Key source directories:**
- `src/main/java/org/example/Cache/`
  - `RedisJsonOperations.java` — RedisJSON command abstraction
  - `JsonSerializer.java` — Jackson-based serialiser/deserialiser
  - `ObjectIdModule.java` — Jackson module for MongoDB `ObjectId`
  - `CacheKeyBuilder.java`
- `src/main/java/org/example/Config/`
  - `IRedisConnectionProvider.java` — interface for connection provider
  - `RedisConnectionManager.java`, `MongoDBConnectionManager.java`
- `src/main/java/org/example/Repositories/`
  - `Mongo/` — reorganised into a sub-package
  - `Cached/CachedAccountRepository.java`, `CachedBoardRepository.java`,
    `CachedPostRepository.java` — write-through caches using RedisJSON
  - `Interfaces/IAccountJsonRepository.java`, `IBoardJsonRepository.java`,
    `IPostJsonRepository.java` — JSON-specific repository interfaces
- `benchmark-results.json` — persisted JMH benchmark result file

**Tests:**
- `org/example/Cache/RedisJsonOperationsTest.java`
- `org/example/Repositories/Cached/Cached*RepositoryJsonTest.java`
  — test JSON read/write paths
- `org/example/Repositories/Cached/Cached*RepositoryObjectTest.java`
  — test Java-object read/write paths
- `org/example/Repositories/Mongo/` — full MongoDB integration tests

**Benchmarks:**
- `org/example/Benchmarks/RepositoryBenchmark.java` — JMH benchmark comparing
  direct MongoDB access vs. cached access

**Notable design decisions:**
- Commit `3d7ec38` ("No partial updates in RedisJSON") documents the decision to always
  replace the full JSON document rather than using partial `JSON.SET` path updates, to
  avoid consistency issues.

**Docker Compose:** 3-node MongoDB replica set + single Redis master (no Sentinel in this
branch, unlike the `MongoDB` branch).

---

### `redis-test` branch

**Tip commit:** `2caa4d3` — Optimization with reading as JSON
**Notable commits:** `ae4c43b` (Repository & benchmark)

The `redis-test` branch explores using **Redis as a standalone data store** (not just a
cache in front of MongoDB). It introduces `AbstractRedisRepository` and concrete
`RedisAccountRepository`, `RedisBoardRepository`, `RedisPostRepository` that store
entities directly in Redis — there is no primary MongoDB read path for these repositories.

**Key source directories:**
- `src/main/java/org/example/Repositories/`
  - `AbstractRedisRepository.java` — base class with common Redis CRUD patterns
  - `RedisAccountRepository.java`, `RedisBoardRepository.java`, `RedisPostRepository.java`
  - `MongoAccountRepository.java` etc. — still present as a comparison point
- `src/main/java/org/example/Config/ObjectIdModule.java`

**Tests:**
- `org/example/Repositories/RedisRepositoryTest.java` — tests for the standalone Redis
  repository

**Benchmarks (`src/test/java/org/example/benchmark/`):**
- `RedisBenchmarkNoCache.java` — baseline with no caching
- `RedisBenchmarkWithCache.java` — with Redis caching
- `RunBenchmark.java` — JMH runner
- `jmh-result.text` — saved benchmark results

**Notable design:**
- Commit `2caa4d3` ("Optimization with reading as JSON") optimises reads by deserialising
  the full JSON document in one Redis call rather than multiple field lookups.

---

### `Cassandra` branch

**Tip commit:** `5554f9c` — Consistency level LOCAL_QUORUM in tests
**Notable commits:** `eb5a4b3` (Cassandra refactorization), `205037d` (Tests),
`4954413` (NTS, replication factor=3), `b9c1015` (logback-test.xml)

The `Cassandra` branch is the most architecturally distinct branch. It **completely
replaces MongoDB with Apache Cassandra 4.1** and redesigns the data model to fit
Cassandra's wide-column, partition-key-driven storage model.

**Technologies:**
- DataStax Java Driver 4.17.0 (`java-driver-core`, `java-driver-query-builder`,
  `java-driver-mapper-runtime`, `java-driver-mapper-processor`)
- Jackson 2.20.0
- Testcontainers 1.20.4 (Cassandra container for integration tests)
- AssertJ 3.27.3
- JMH 1.37
- Java 24

**Key source directories:**
- `src/main/java/org/example/Config/CassandraConnectionManager.java`
  — creates keyspace with `NetworkTopologyStrategy`, RF=3
- `src/main/java/org/example/Dao/`
  — DataStax mapper `@Dao` interfaces: `AccountDao`, `AccountByEmailDao`, `BoardDao`,
  `BoardMemberDao`, `PostDao`, `PostByBoardDao`, `PostByCreatorDao`, `CommentDao`,
  `PostReactionDao`, `CommentReactionDao`
- `src/main/java/org/example/Entities/`
  — Cassandra-specific entities: `Account`, `AccountByEmail`, `Board`, `BoardMember`,
  `Post`, `PostByBoard`, `PostByCreator`, `Comment`, `PostReaction`, `CommentReaction`,
  `ReactionType`
- `src/main/java/org/example/Repositories/`
  — `CassandraAccountRepository`, `CassandraBoardRepository`, `CassandraPostRepository`
- `src/main/java/org/example/Mappers/SnsMapper.java` — DataStax `@Mapper` interface
- `src/main/resources/schema.cql` — full CQL DDL for all tables
- `src/main/resources/cassandra.properties`
- `docs/CASSANDRA_CONFIGURATION.md` — detailed explanation of configuration choices

**Cassandra schema design:**
The schema uses the **table-per-query pattern** to handle Cassandra's partition key
requirement. Data is intentionally denormalised:

| Table | Partition Key | Purpose |
|-------|--------------|---------|
| `accounts` | `id` | Primary account lookup |
| `accounts_by_email` | `email` | Email-based login |
| `boards` | `id` | Primary board lookup |
| `board_members` | `board_id` | Members of a board |
| `posts` | `id` | Primary post lookup |
| `posts_by_board` | `board_id` | Posts in a board (sorted by time) |
| `posts_by_creator` | `creator_id` | Posts by an account (sorted by time) |
| `comments` | `post_id` | Comments on a post |
| `post_reactions` | `post_id` | Reactions on posts |
| `comment_reactions` | `(post_id, comment_id)` | Reactions on comments |

**Consistency levels:**
- Reads and writes: `LOCAL_QUORUM` (majority of replicas in the local DC must agree)
- Lightweight transactions: `LOCAL_SERIAL`
- With RF=3 in one DC, `LOCAL_QUORUM` tolerates 1 node failure

**Tests:**
- `BaseCassandraRepositoryTest.java` — Testcontainers base test with automatic schema init
- `CassandraAccountRepositoryTest.java`, `CassandraBoardRepositoryTest.java`,
  `CassandraPostRepositoryTest.java`
- `DataModelMappingTest.java`, `EntityConversionTest.java`

**Docker Compose:**
- 3-node Cassandra cluster using `GossipingPropertyFileSnitch` with nodes in separate
  virtual racks (`rack1`, `rack2`, `rack3`) within `dc1`
- Ports: `9042` (node1), `9043` (node2), `9044` (node3)

---

### `Kafka` branch

**Tip commit:** `f5a1081` — Avro schema
**Notable commits:** `ceab7eb` (Kafka data model and connection), `d704b3c` (Services & tests),
`515b60b` (Logback config)

The `Kafka` branch adds **Apache Kafka** as an event streaming layer. **MongoDB** remains
the primary persistent data store; Kafka is used to publish domain events when boards or
posts are created. A consumer service processes these events and stores them for
idempotency tracking.

**Technologies:**
- Apache Kafka Client 3.9.0 (KRaft mode — no ZooKeeper)
- Apache Avro 1.11.3
- Confluent Kafka Avro Serializer 7.6.0
- Confluent Schema Registry (via Confluent Maven repository)
- MongoDB Driver 5.6.0 (same as `Redis` branch)
- Jedis 7.1.0, Jackson 2.20.0, JMH 1.37
- Java 23

**Key source directories:**
- `src/main/avro/`
  - `BoardCreated.avsc` — Avro schema for board creation events
  - `PostCreated.avsc` — Avro schema for post creation events
- `src/main/java/org/example/Kafka/`
  - `KafkaProducerService.java` — publishes `BoardCreated` and `PostCreated` events
  - `KafkaConsumerService.java` — consumes events from Kafka topics
  - `ConsumerRunner.java` — manages the consumer thread lifecycle
  - `Messages/BoardMessage.java`, `Messages/PostMessage.java` — message wrapper classes
- `src/main/java/org/example/Entities/ConsumedMessage.java`
  — MongoDB entity for tracking processed message IDs (idempotency)
- `src/main/java/org/example/Repositories/MongoConsumedMessageRepository.java`
  — stores consumed Kafka message IDs in MongoDB
- `src/main/resources/kafka.properties` — Kafka broker, schema registry, and group config
- `src/test/java/KafkaTest.java` — Kafka integration test
- `src/test/resources/kafka-test.properties`

**Avro schema highlights:**
- `BoardCreated` — contains `messageId`, `timestamp`, `eventType`, and a nested `Board`
  record (with embedded `AccountSnapshot` for the owner)
- `PostCreated` — contains `messageId`, `timestamp`, `eventType`, and a nested `PostData`
  record (with `PostAccountSnapshot` for creator and `PostBoardSnapshot` with a nested
  `PostBoardOwnerSnapshot` for the board)
- Both schemas use `timestamp-millis` logical type for time fields
- Avro Java classes are **code-generated** at build time from `.avsc` files via the
  `avro-maven-plugin`

**Docker Compose:**
- 3-node MongoDB replica set (same as other branches)
- 3-node Kafka cluster using **KRaft mode** (no ZooKeeper) — ports `9092`, `9093`, `9094`
  — topics `boards` and `posts` created with 3 partitions, RF=3
- **Confluent Schema Registry** on port `8081` (compatibility level: `BACKWARD`)

---

## NoSQL Technologies Covered

| Technology | Version | Use Case in This Project |
|------------|---------|--------------------------|
| MongoDB | 8.0 (replica set) | Primary document store, schema validation, optimistic locking |
| Redis (with RedisJSON / redis-stack) | 7.x | Cache tier in front of MongoDB, standalone store |
| Apache Cassandra | 4.1 (3-node cluster) | Wide-column primary store, denormalised schema |
| Apache Kafka | 3.9.0 (KRaft) | Event streaming, domain events for board/post creation |
| Confluent Schema Registry | 7.6.0 | Avro schema management for Kafka |

---

## Local Development Setup

### Prerequisites

- **Java 23 or 24** (varies by branch — check the `maven.compiler.release` in `pom.xml`)
- **Maven 3.8+**
- **Docker Desktop** (or Docker Engine + Compose plugin)
- Sufficient RAM for multi-node clusters (MongoDB replica set uses ~1 GB, Cassandra cluster
  uses 3 × 512 MB heap)

---

## Running with Docker Compose

Each branch has its own `docker-compose.yml`. Start the required infrastructure before
running tests or the application.

```bash
# Start all services in detached mode
docker compose up -d

# Wait for health checks to pass (especially important for Cassandra and Kafka)
docker compose ps

# Tail logs from a specific service
docker compose logs -f mongo1

# Stop and remove containers (but keep volumes)
docker compose stop

# Full teardown including volumes
docker compose down -v
```

### Branch-specific notes

| Branch | Services started | Startup time |
|--------|-----------------|--------------|
| `MongoDB` | 3× MongoDB + `mongoinit` + 3× Redis (master+replicas) + 3× Redis Sentinel | ~30 s |
| `Redis` | 3× MongoDB + `mongoinit` + 1× Redis master | ~20 s |
| `redis-test` | 3× MongoDB + `mongoinit` + 1× Redis master | ~20 s |
| `Cassandra` | 3× Cassandra (sequential start, each waits for previous) | ~3–5 min |
| `Kafka` | 3× MongoDB + `mongoinit` + 3× Kafka (KRaft) + `kafka-init` + Schema Registry | ~60 s |

**Cassandra:** The cluster takes several minutes to become fully healthy because each node
waits for the previous one to pass its `healthcheck` (`cqlsh -e "describe keyspaces"`).
Do not attempt to run tests until all three nodes show `healthy`.

**MongoDB replica set:** Initialisation happens automatically via the `mongoinit` container,
which calls `rs.initiate(...)` after all three nodes are healthy.

---

## Running Benchmarks

JMH benchmarks are located in `src/test/java/**/Benchmarks/` or `**/benchmark/`.

### Build the benchmark JAR

```bash
mvn clean package
```

This produces `target/benchmarks.jar`.

### Run all benchmarks

```bash
java -jar target/benchmarks.jar
```

### Run a specific benchmark

```bash
# List available benchmarks
java -jar target/benchmarks.jar -l

# Run a specific benchmark class
java -jar target/benchmarks.jar CacheBenchmark

# Customise fork count, warmup, and measurement iterations
java -jar target/benchmarks.jar -f 1 -wi 3 -i 5 CacheBenchmark
```

### Benchmark classes per branch

| Branch | Benchmark Class | What it measures |
|--------|----------------|-----------------|
| `MongoDB` | `CacheBenchmark`, `EnhancedCacheBenchmark`, `ExtendedCacheBenchmark` | Cache hit/miss, bulk vs single |
| `Redis` | `RepositoryBenchmark` | Direct MongoDB vs Redis-cached access |
| `redis-test` | `RedisBenchmarkNoCache`, `RedisBenchmarkWithCache` | No-cache vs with-cache comparison |
| `Cassandra` | (JMH dependency present but no benchmark class found in this history) | — |

Pre-run benchmark results are committed in `benchmark-results.json` (Redis branch) and
`jmh-result.text` (redis-test branch).

---

## Configuration Notes

### MongoDB (`mongodb.properties` / `mongodb-test.properties`)

```properties
mongodb.uri=mongodb://mongo1:27017,mongo2:27018,mongo3:27019/?replicaSet=rs0
mongodb.database=sns
```

The URI must reference all replica set members with the `replicaSet=rs0` parameter.
Connection management is handled by `MongoDBConnectionManager` as a singleton.

### Redis (`redis.properties` / `redis-test.properties`)

```properties
redis.host=localhost
redis.port=6379
redis.maxTotal=10
redis.maxIdle=5
```

On the `MongoDB` branch, `RedisConnectionManager` supports Sentinel mode. Adjust
`redis.sentinel.*` properties to enable automatic failover.

### Cassandra (`cassandra.properties`)

```properties
cassandra.contact-points=localhost
cassandra.port=9042
cassandra.datacenter=dc1
cassandra.keyspace=sns
```

`CassandraConnectionManager` creates the keyspace on startup with:

```java
CREATE KEYSPACE IF NOT EXISTS sns
WITH replication = {'class': 'NetworkTopologyStrategy', 'dc1': 3}
AND durable_writes = true;
```

Consistency levels are set per session:
- Default read/write consistency: `LOCAL_QUORUM`
- Lightweight transaction serial consistency: `LOCAL_SERIAL`

See `docs/CASSANDRA_CONFIGURATION.md` for a detailed rationale.

### Kafka (`kafka.properties` / `kafka-test.properties`)

```properties
kafka.bootstrap.servers=localhost:9092
kafka.schema.registry.url=http://localhost:8081
kafka.group.id=sns-consumer-group
kafka.topics.boards=boards
kafka.topics.posts=posts
```

Avro serializers require the Schema Registry to be reachable. On startup the Avro Maven
plugin registers schemas automatically; during tests the schemas are registered against
the local Schema Registry container.

---

## Data Model Notes

### Snapshot pattern

To avoid expensive cross-document lookups, the evolved model embeds **snapshots** of
related entities at write time:

- A `Post` embeds an `AccountSnapshot` (id, username, email) of its creator and a
  `BoardSnapshot` (id, name, owner snapshot) of the board it was posted in.
- A `Board` embeds an `AccountSnapshot` of its owner and a list of `BoardMember` objects.

Snapshots become stale if the source entity is updated (e.g., a user changes their
username). This is an accepted trade-off for read performance and is a standard pattern
in document databases.

### Optimistic concurrency control

All entities carry an integer `version` field. Before updating a document, the repository
checks that the in-memory version matches the stored version. If they differ, the update
is rejected with a concurrency exception.

### Cassandra-specific model differences

The Cassandra branch does not use `ObjectId` or MongoDB BSON types. All IDs are
`java.util.UUID`. The entity structure is Cassandra-table-mapped via DataStax mapper
annotations (`@CqlName`, `@PartitionKey`, `@ClusteringColumn`). Data is denormalized
across multiple tables per access pattern.

---

## Serialization / Avro Notes

### Jackson (MongoDB / Redis / Kafka branches)

All document serialization uses Jackson 2.20.0. The following custom modules and type
adapters are registered:

- `JavaTimeModule` / `jackson-datatype-jsr310` — handles `Instant` and other Java time
  types
- `ObjectIdDeserializer` / `ObjectIdModule` — handles MongoDB `ObjectId` serialisation
  as a hex string (not as a BSON embedded document)
- `AccountTypeAdapter` (MongoDB branch) — custom polymorphic deserialization for the
  abstract `Account` type

### Apache Avro (Kafka branch)

Kafka events use **Apache Avro** schemas stored in `src/main/avro/`:

| Schema file | Event | Topics |
|-------------|-------|--------|
| `BoardCreated.avsc` | Board creation event | `boards` |
| `PostCreated.avsc` | Post creation event | `posts` |

Key design decisions in the Avro schemas:

- All timestamps use the `timestamp-millis` logical type on a `long` field.
- MongoDB `ObjectId` values are serialized as `string` (hex representation).
- The `version` field carries an optimistic lock version forward into the event.
- Schema compatibility level is `BACKWARD` (new schema can read old records).

Java classes for the Avro schemas are **code-generated** at `generate-sources` phase
by the `avro-maven-plugin`. Do not manually edit generated files in `target/`.
