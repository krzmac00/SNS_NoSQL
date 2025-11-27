package org.example.Config;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.ReadPreference;
import com.mongodb.WriteConcern;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

public class MongoDBConnectionManager {
    private static final Logger logger = LoggerFactory.getLogger(MongoDBConnectionManager.class);
    private static MongoDBConnectionManager instance;
    private final MongoClient mongoClient;
    private final String databaseName;

    private MongoDBConnectionManager() {
        Properties properties = loadProperties("mongodb.properties");
        String connectionUri = properties.getProperty("connection.uri");
        this.databaseName = properties.getProperty("database.name");

        ConnectionString connectionString = new ConnectionString(connectionUri);

        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(connectionString)
                .applyToConnectionPoolSettings(builder -> builder
                        .maxSize(50)
                        .minSize(5)
                        .maxWaitTime(120, TimeUnit.SECONDS))
                .applyToSocketSettings(builder -> builder
                        .connectTimeout(10, TimeUnit.SECONDS)
                        .readTimeout(15, TimeUnit.SECONDS))
                .readPreference(ReadPreference.primaryPreferred())
                .writeConcern(WriteConcern.MAJORITY)
                .build();

        this.mongoClient = MongoClients.create(settings);
        logger.info("MongoDB connection established to database: {}", databaseName);
    }

    private MongoDBConnectionManager(String propertiesFile) {
        Properties properties = loadProperties(propertiesFile);
        String connectionUri = properties.getProperty("connection.uri");
        this.databaseName = properties.getProperty("database.name");

        ConnectionString connectionString = new ConnectionString(connectionUri);

        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(connectionString)
                .applyToConnectionPoolSettings(builder -> builder
                        .maxSize(50)
                        .minSize(5)
                        .maxWaitTime(120, TimeUnit.SECONDS))
                .applyToSocketSettings(builder -> builder
                        .connectTimeout(10, TimeUnit.SECONDS)
                        .readTimeout(15, TimeUnit.SECONDS))
                .readPreference(ReadPreference.primaryPreferred())
                .writeConcern(WriteConcern.MAJORITY)
                .build();

        this.mongoClient = MongoClients.create(settings);
        logger.info("MongoDB connection established to database: {}", databaseName);
    }

    private Properties loadProperties(String fileName) {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(fileName)) {
            if (input == null) {
                throw new RuntimeException("Unable to find " + fileName);
            }
            properties.load(input);
        } catch (IOException e) {
            throw new RuntimeException("Error loading " + fileName, e);
        }
        return properties;
    }

    public static synchronized MongoDBConnectionManager getInstance() {
        if (instance == null) {
            instance = new MongoDBConnectionManager();
        }
        return instance;
    }

    public static synchronized MongoDBConnectionManager getInstance(String propertiesFile) {
        if (instance == null) {
            instance = new MongoDBConnectionManager(propertiesFile);
        }
        return instance;
    }

    public static synchronized void resetInstance() {
        if (instance != null) {
            instance.close();
            instance = null;
        }
    }

    public MongoClient getMongoClient() {
        return mongoClient;
    }

    public MongoDatabase getDatabase() {
        return mongoClient.getDatabase(databaseName);
    }

    public MongoCollection<Document> getCollection(String collectionName) {
        return getDatabase().getCollection(collectionName);
    }

    public void close() {
        if (mongoClient != null) {
            mongoClient.close();
            logger.info("MongoDB connection closed");
        }
    }
}
