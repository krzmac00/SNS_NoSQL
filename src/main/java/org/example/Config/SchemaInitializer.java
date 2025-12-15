package org.example.Config;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.CreateCollectionOptions;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.ValidationOptions;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SchemaInitializer {
    private static final Logger logger = LoggerFactory.getLogger(SchemaInitializer.class);

    // Embedded Account schema (shallow - without nested boards to avoid circular references)
    private static Document getEmbeddedAccountSchema() {
        return new Document()
                .append("bsonType", "object")
                .append("required", java.util.Arrays.asList("_id", "email", "password", "accountType", "version"))
                .append("properties", new Document()
                        .append("_id", new Document("bsonType", "objectId"))
                        .append("email", new Document()
                                .append("bsonType", "string")
                                .append("pattern", "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$"))
                        .append("password", new Document()
                                .append("bsonType", "string")
                                .append("minLength", 6))
                        .append("accountType", new Document()
                                .append("enum", java.util.Arrays.asList("USER", "ADMIN")))
                        .append("version", new Document()
                                .append("bsonType", "int")
                                .append("minimum", 0))
                        .append("boards", new Document()
                                .append("bsonType", "array")));
    }

    // Embedded Board schema (shallow - without nested members to avoid circular references)
    private static Document getEmbeddedBoardSchema() {
        return new Document()
                .append("bsonType", "object")
                .append("required", java.util.Arrays.asList("_id", "name", "version"))
                .append("properties", new Document()
                        .append("_id", new Document("bsonType", "objectId"))
                        .append("name", new Document()
                                .append("bsonType", "string")
                                .append("minLength", 1)
                                .append("maxLength", 100))
                        .append("version", new Document()
                                .append("bsonType", "int")
                                .append("minimum", 0))
                        .append("members", new Document()
                                .append("bsonType", "array")));
    }

    public static void initializeSchema(MongoDatabase database) {
        createAccountsCollection(database);
        createBoardsCollection(database);
        createPostsCollection(database);
        logger.info("MongoDB schema initialization complete");
    }

    private static void createAccountsCollection(MongoDatabase database) {
        try {
            Document accountSchema = new Document("$jsonSchema", new Document()
                    .append("bsonType", "object")
                    .append("required", java.util.Arrays.asList("email", "password", "accountType", "version"))
                    .append("properties", new Document()
                            .append("email", new Document()
                                    .append("bsonType", "string")
                                    .append("pattern", "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")
                                    .append("description", "Must be a valid email"))
                            .append("password", new Document()
                                    .append("bsonType", "string")
                                    .append("minLength", 6)
                                    .append("description", "Password must be at least 6 characters"))
                            .append("accountType", new Document()
                                    .append("enum", java.util.Arrays.asList("USER", "ADMIN"))
                                    .append("description", "Must be USER or ADMIN"))
                            .append("version", new Document()
                                    .append("bsonType", "int")
                                    .append("minimum", 0))
                            .append("boards", new Document()
                                    .append("bsonType", "array")
                                    .append("items", getEmbeddedBoardSchema())
                                    .append("description", "Embedded board documents"))));

            ValidationOptions validationOptions = new ValidationOptions()
                    .validator(accountSchema)
                    .validationLevel(com.mongodb.client.model.ValidationLevel.STRICT)
                    .validationAction(com.mongodb.client.model.ValidationAction.ERROR);

            CreateCollectionOptions options = new CreateCollectionOptions()
                    .validationOptions(validationOptions);

            if (!collectionExists(database, "accounts")) {
                database.createCollection("accounts", options);
                logger.info("Created accounts collection with validation");
            }

            // Create unique index on email
            database.getCollection("accounts").createIndex(
                    new Document("email", 1),
                    new IndexOptions().unique(true)
            );
            logger.info("Created unique index on accounts.email");

        } catch (Exception e) {
            logger.warn("Accounts collection may already exist: {}", e.getMessage());
        }
    }

    private static void createBoardsCollection(MongoDatabase database) {
        try {
            Document boardSchema = new Document("$jsonSchema", new Document()
                    .append("bsonType", "object")
                    .append("required", java.util.Arrays.asList("name", "version"))
                    .append("properties", new Document()
                            .append("name", new Document()
                                    .append("bsonType", "string")
                                    .append("minLength", 1)
                                    .append("maxLength", 100))
                            .append("version", new Document()
                                    .append("bsonType", "int")
                                    .append("minimum", 0))
                            .append("members", new Document()
                                    .append("bsonType", "array")
                                    .append("items", getEmbeddedAccountSchema())
                                    .append("description", "Embedded account documents"))));

            ValidationOptions validationOptions = new ValidationOptions()
                    .validator(boardSchema);

            CreateCollectionOptions options = new CreateCollectionOptions()
                    .validationOptions(validationOptions);

            if (!collectionExists(database, "boards")) {
                database.createCollection("boards", options);
                logger.info("Created boards collection with validation");
            }

            database.getCollection("boards").createIndex(new Document("members._id", 1));
            logger.info("Created index on boards.members._id");

        } catch (Exception e) {
            logger.warn("Boards collection may already exist: {}", e.getMessage());
        }
    }

    private static void createPostsCollection(MongoDatabase database) {
        try {
            Document commentSchema = new Document()
                    .append("bsonType", "object")
                    .append("required", java.util.Arrays.asList("_id", "content", "creator", "version"))
                    .append("properties", new Document()
                            .append("_id", new Document("bsonType", "objectId"))
                            .append("content", new Document()
                                    .append("bsonType", "string")
                                    .append("minLength", 1))
                            .append("creator", getEmbeddedAccountSchema())
                            .append("version", new Document()
                                    .append("bsonType", "int")
                                    .append("minimum", 0)));

            Document postSchema = new Document("$jsonSchema", new Document()
                    .append("bsonType", "object")
                    .append("required", java.util.Arrays.asList("content", "creator", "board", "version"))
                    .append("properties", new Document()
                            .append("content", new Document()
                                    .append("bsonType", "string")
                                    .append("minLength", 1))
                            .append("creator", getEmbeddedAccountSchema())
                            .append("board", getEmbeddedBoardSchema())
                            .append("version", new Document()
                                    .append("bsonType", "int")
                                    .append("minimum", 0))
                            .append("comments", new Document()
                                    .append("bsonType", "array")
                                    .append("items", commentSchema))));

            ValidationOptions validationOptions = new ValidationOptions()
                    .validator(postSchema);

            CreateCollectionOptions options = new CreateCollectionOptions()
                    .validationOptions(validationOptions);

            if (!collectionExists(database, "posts")) {
                database.createCollection("posts", options);
                logger.info("Created posts collection with validation");
            }

            database.getCollection("posts").createIndex(new Document("board._id", 1));
            database.getCollection("posts").createIndex(new Document("creator._id", 1));
            logger.info("Created indexes on posts.board._id and posts.creator._id");

        } catch (Exception e) {
            logger.warn("Posts collection may already exist: {}", e.getMessage());
        }
    }

    private static boolean collectionExists(MongoDatabase database, String collectionName) {
        for (String name : database.listCollectionNames()) {
            if (name.equals(collectionName)) {
                return true;
            }
        }
        return false;
    }
}
