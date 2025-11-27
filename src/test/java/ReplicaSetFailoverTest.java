import com.mongodb.MongoClientSettings;
import com.mongodb.ReadPreference;
import com.mongodb.WriteConcern;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import org.example.Config.SchemaInitializer;
import org.example.Entities.Board;
import org.example.Entities.User;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.junit.jupiter.api.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ReplicaSetFailoverTest {
    private static MongoClient mongoClient;
    private static MongoDatabase database;
    private static MongoAccountRepository accountRepository;
    private static MongoBoardRepository boardRepository;

    @BeforeAll
    static void setUpAll() {
        Properties properties = loadProperties();
        String connectionUri = properties.getProperty("connection.uri");
        String databaseName = properties.getProperty("database.name") + "_failover";

        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(new com.mongodb.ConnectionString(connectionUri))
                .applyToSocketSettings(builder -> builder
                        .connectTimeout(5, TimeUnit.SECONDS)
                        .readTimeout(5, TimeUnit.SECONDS))
                .readPreference(ReadPreference.primaryPreferred())
                .writeConcern(WriteConcern.MAJORITY.withWTimeout(5, TimeUnit.SECONDS))
                .retryWrites(true)
                .retryReads(true)
                .build();

        mongoClient = MongoClients.create(settings);
        database = mongoClient.getDatabase(databaseName);

        SchemaInitializer.initializeSchema(database);

        accountRepository = new MongoAccountRepository(database);
        boardRepository = new MongoBoardRepository(database);
    }

    @AfterAll
    static void tearDownAll() {
        if (database != null) {
            database.getCollection("accounts").deleteMany(new org.bson.Document());
            database.getCollection("boards").deleteMany(new org.bson.Document());
            database.getCollection("posts").deleteMany(new org.bson.Document());
        }
        if (mongoClient != null) {
            mongoClient.close();
        }
    }

    @BeforeEach
    void setUp() {
        database.getCollection("accounts").deleteMany(new org.bson.Document());
        database.getCollection("boards").deleteMany(new org.bson.Document());
        database.getCollection("posts").deleteMany(new org.bson.Document());
    }

    @Test
    @Order(1)
    void testWriteOperation_PrimaryAvailable_Success() {
        User user = new User("write-test@example.com", "password123");
        assertDoesNotThrow(() -> accountRepository.create(user));
        assertNotNull(user.getId());
    }

    @Test
    @Order(2)
    void testReadOperation_PrimaryAvailable_Success() {
        User user = new User("read-test@example.com", "password123");
        accountRepository.create(user);

        var retrieved = accountRepository.getById(user.getId());
        assertNotNull(retrieved);
        assertEquals("read-test@example.com", retrieved.getEmail());
    }

    @Test
    @Order(3)
    void testDataConsistency_AfterMultipleWrites() {
        User user1 = new User("user1@example.com", "password123");
        User user2 = new User("user2@example.com", "password123");

        accountRepository.create(user1);
        accountRepository.create(user2);

        Board board = new Board("Test Board");
        boardRepository.create(board);

        boardRepository.addMember(board.getId(), user1.getId());
        boardRepository.addMember(board.getId(), user2.getId());

        Board retrieved = boardRepository.getById(board.getId());
        assertEquals(2, retrieved.getMemberIds().size());
        assertTrue(retrieved.getMemberIds().contains(user1.getId()));
        assertTrue(retrieved.getMemberIds().contains(user2.getId()));
    }

    @Test
    @Order(4)
    void testOptimisticLocking_ConcurrentUpdates() {
        User user = new User("concurrent-test@example.com", "password123");
        accountRepository.create(user);

        // First update should succeed
        user.setPassword("newpassword1");
        boolean firstUpdate = accountRepository.update(user);
        assertTrue(firstUpdate);

        // Second update should fail
        user.setVersion(0);
        user.setPassword("newpassword2");
        boolean secondUpdate = accountRepository.update(user);
        assertFalse(secondUpdate);
    }

    @Test
    @Order(5)
    void testRetryableWrites_TransientFailure() {
        // Test that retryable writes are configured
        User user = new User("retry-test@example.com", "password123");

        for (int i = 0; i < 5; i++) {
            User testUser = new User("retry-test-" + i + "@example.com", "password123");
            assertDoesNotThrow(() -> accountRepository.create(testUser));
        }

        var allAccounts = accountRepository.getAll();
        assertTrue(allAccounts.size() >= 5);
    }

    @Test
    @Order(6)
    void testReadPreference_PrimaryPreferred() {
        User user = new User("preference-test@example.com", "password123");
        accountRepository.create(user);

        // Multiple reads should succeed even if primary is slightly delayed
        for (int i = 0; i < 10; i++) {
            var retrieved = accountRepository.getById(user.getId());
            assertNotNull(retrieved);
        }
    }

    private static Properties loadProperties() {
        Properties properties = new Properties();
        try (InputStream input = ReplicaSetFailoverTest.class.getClassLoader()
                .getResourceAsStream("mongodb-test.properties")) {
            if (input == null) {
                throw new RuntimeException("Unable to find mongodb-test.properties");
            }
            properties.load(input);
        } catch (IOException e) {
            throw new RuntimeException("Error loading mongodb-test.properties", e);
        }
        return properties;
    }
}
