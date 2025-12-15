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

    // AccountSnapshot schema (Id, username, email) - shallow copy
    private static Document getAccountSnapshotSchema() {
        return new Document()
                .append("bsonType", "object")
                .append("required", java.util.Arrays.asList("_id", "username", "email"))
                .append("properties", new Document()
                        .append("_id", new Document("bsonType", "objectId"))
                        .append("username", new Document()
                                .append("bsonType", "string")
                                .append("minLength", 1))
                        .append("email", new Document()
                                .append("bsonType", "string")
                                .append("pattern", "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$")));
    }

    // BoardMember schema (account: AccountSnapshot, joinedAt: Date)
    private static Document getBoardMemberSchema() {
        return new Document()
                .append("bsonType", "object")
                .append("required", java.util.Arrays.asList("account"))
                .append("properties", new Document()
                        .append("account", getAccountSnapshotSchema())
                        .append("joinedAt", new Document()
                                .append("bsonType", java.util.Arrays.asList("date", "null"))));
    }

    // BoardSnapshot schema (Id, name, owner: AccountSnapshot)
    private static Document getBoardSnapshotSchema() {
        return new Document()
                .append("bsonType", "object")
                .append("required", java.util.Arrays.asList("_id", "name", "owner"))
                .append("properties", new Document()
                        .append("_id", new Document("bsonType", "objectId"))
                        .append("name", new Document()
                                .append("bsonType", "string")
                                .append("minLength", 1)
                                .append("maxLength", 100))
                        .append("owner", getAccountSnapshotSchema()));
    }

    // Reaction schema (account: AccountSnapshot, leftAt: Date, reactionType: enum)
    private static Document getReactionSchema() {
        return new Document()
                .append("bsonType", "object")
                .append("required", java.util.Arrays.asList("account", "reactionType"))
                .append("properties", new Document()
                        .append("account", getAccountSnapshotSchema())
                        .append("leftAt", new Document()
                                .append("bsonType", java.util.Arrays.asList("date", "null")))
                        .append("reactionType", new Document()
                                .append("enum", java.util.Arrays.asList("LIKE", "DISLIKE"))));
    }

    // Comment schema
    private static Document getCommentSchema() {
        return new Document()
                .append("bsonType", "object")
                .append("required", java.util.Arrays.asList("_id", "content", "creator", "version"))
                .append("properties", new Document()
                        .append("_id", new Document("bsonType", "objectId"))
                        .append("content", new Document()
                                .append("bsonType", "string")
                                .append("minLength", 1))
                        .append("creator", getAccountSnapshotSchema())
                        .append("createdAt", new Document()
                                .append("bsonType", java.util.Arrays.asList("date", "null")))
                        .append("version", new Document()
                                .append("bsonType", "int")
                                .append("minimum", 0))
                        .append("reactions", new Document()
                                .append("bsonType", "array")
                                .append("items", getReactionSchema())));
    }

    // Post schema (for embedding in Board)
    private static Document getPostSchema() {
        return new Document()
                .append("bsonType", "object")
                .append("required", java.util.Arrays.asList("_id", "content", "creator", "board", "version"))
                .append("properties", new Document()
                        .append("_id", new Document("bsonType", "objectId"))
                        .append("content", new Document()
                                .append("bsonType", "string")
                                .append("minLength", 1))
                        .append("creator", getAccountSnapshotSchema())
                        .append("board", getBoardSnapshotSchema())
                        .append("createdAt", new Document()
                                .append("bsonType", java.util.Arrays.asList("date", "null")))
                        .append("version", new Document()
                                .append("bsonType", "int")
                                .append("minimum", 0))
                        .append("comments", new Document()
                                .append("bsonType", "array")
                                .append("items", getCommentSchema()))
                        .append("reactions", new Document()
                                .append("bsonType", "array")
                                .append("items", getReactionSchema())));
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
                    .append("required", java.util.Arrays.asList("username", "email", "password", "accountType", "version"))
                    .append("properties", new Document()
                            .append("username", new Document()
                                    .append("bsonType", "string")
                                    .append("minLength", 1)
                                    .append("description", "Username is required"))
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
                            .append("createdAt", new Document()
                                    .append("bsonType", java.util.Arrays.asList("date", "null")))
                            .append("version", new Document()
                                    .append("bsonType", "int")
                                    .append("minimum", 0))
                            .append("boardIds", new Document()
                                    .append("bsonType", "array")
                                    .append("items", new Document("bsonType", "objectId"))
                                    .append("description", "References to boards"))
                            .append("postIds", new Document()
                                    .append("bsonType", "array")
                                    .append("items", new Document("bsonType", "objectId"))
                                    .append("description", "References to posts"))
                            .append("commentIds", new Document()
                                    .append("bsonType", "array")
                                    .append("items", new Document("bsonType", "objectId"))
                                    .append("description", "References to comments"))));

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
                    .append("required", java.util.Arrays.asList("name", "owner", "version"))
                    .append("properties", new Document()
                            .append("name", new Document()
                                    .append("bsonType", "string")
                                    .append("minLength", 1)
                                    .append("maxLength", 100))
                            .append("owner", getAccountSnapshotSchema())
                            .append("createdAt", new Document()
                                    .append("bsonType", java.util.Arrays.asList("date", "null")))
                            .append("version", new Document()
                                    .append("bsonType", "int")
                                    .append("minimum", 0))
                            .append("members", new Document()
                                    .append("bsonType", "array")
                                    .append("items", getBoardMemberSchema())
                                    .append("description", "Embedded board member documents"))
                            .append("posts", new Document()
                                    .append("bsonType", "array")
                                    .append("items", getPostSchema())
                                    .append("description", "Embedded post documents"))));

            ValidationOptions validationOptions = new ValidationOptions()
                    .validator(boardSchema);

            CreateCollectionOptions options = new CreateCollectionOptions()
                    .validationOptions(validationOptions);

            if (!collectionExists(database, "boards")) {
                database.createCollection("boards", options);
                logger.info("Created boards collection with validation");
            }

            database.getCollection("boards").createIndex(new Document("members.account._id", 1));
            database.getCollection("boards").createIndex(new Document("owner._id", 1));
            logger.info("Created indexes on boards.members.account._id and boards.owner._id");

        } catch (Exception e) {
            logger.warn("Boards collection may already exist: {}", e.getMessage());
        }
    }

    private static void createPostsCollection(MongoDatabase database) {
        try {
            Document postSchema = new Document("$jsonSchema", new Document()
                    .append("bsonType", "object")
                    .append("required", java.util.Arrays.asList("content", "creator", "board", "version"))
                    .append("properties", new Document()
                            .append("content", new Document()
                                    .append("bsonType", "string")
                                    .append("minLength", 1))
                            .append("creator", getAccountSnapshotSchema())
                            .append("board", getBoardSnapshotSchema())
                            .append("createdAt", new Document()
                                    .append("bsonType", java.util.Arrays.asList("date", "null")))
                            .append("version", new Document()
                                    .append("bsonType", "int")
                                    .append("minimum", 0))
                            .append("comments", new Document()
                                    .append("bsonType", "array")
                                    .append("items", getCommentSchema()))
                            .append("reactions", new Document()
                                    .append("bsonType", "array")
                                    .append("items", getReactionSchema()))));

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
