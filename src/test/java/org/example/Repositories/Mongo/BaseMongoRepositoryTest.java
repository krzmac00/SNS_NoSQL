package org.example.Repositories.Mongo;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import org.example.Config.SchemaInitializer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public abstract class BaseMongoRepositoryTest {
    protected static MongoClient mongoClient;
    protected static MongoDatabase database;
    protected static String databaseName;

    @BeforeAll
    static void setUpAll() {
        Properties properties = loadProperties();
        String connectionUri = properties.getProperty("connection.uri");
        databaseName = properties.getProperty("database.name");

        mongoClient = MongoClients.create(connectionUri);
        database = mongoClient.getDatabase(databaseName);

        // Drop collections to ensure fresh schema
        database.getCollection("posts").drop();
        database.getCollection("boards").drop();
        database.getCollection("accounts").drop();

        SchemaInitializer.initializeSchema(database);
    }

    @AfterAll
    static void tearDownAll() {
        if (mongoClient != null) {
            mongoClient.close();
        }
    }

    @BeforeEach
    void setUp() {
        clearCollections();
    }

    @AfterEach
    void tearDown() {
        clearCollections();
    }

    protected void clearCollections() {
        database.getCollection("accounts").deleteMany(new org.bson.Document());
        database.getCollection("boards").deleteMany(new org.bson.Document());
        database.getCollection("posts").deleteMany(new org.bson.Document());
    }

    private static Properties loadProperties() {
        Properties properties = new Properties();
        try (InputStream input = BaseMongoRepositoryTest.class.getClassLoader()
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
