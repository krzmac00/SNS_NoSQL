import com.mongodb.MongoWriteException;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.User;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.example.Repositories.MongoPostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SchemaValidationTest extends BaseMongoRepositoryTest {
    private MongoAccountRepository accountRepository;
    private MongoBoardRepository boardRepository;
    private MongoPostRepository postRepository;

    @BeforeEach
    void setUpRepository() {
        accountRepository = new MongoAccountRepository(database);
        boardRepository = new MongoBoardRepository(database);
        postRepository = new MongoPostRepository(database);
    }

    @Test
    void testCreateAccount_InvalidEmail_Rejected() {
        Document invalidDoc = new Document()
                .append("username", "testuser")
                .append("email", "invalid-email")
                .append("password", "password123")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boardIds", java.util.List.of())
                .append("postIds", java.util.List.of())
                .append("commentIds", java.util.List.of());

        assertThrows(MongoWriteException.class, () ->
                database.getCollection("accounts").insertOne(invalidDoc));
    }

    @Test
    void testCreateAccount_ShortPassword_Rejected() {
        Document invalidDoc = new Document()
                .append("username", "testuser")
                .append("email", "test@example.com")
                .append("password", "short")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boardIds", java.util.List.of())
                .append("postIds", java.util.List.of())
                .append("commentIds", java.util.List.of());

        assertThrows(MongoWriteException.class, () ->
                database.getCollection("accounts").insertOne(invalidDoc));
    }

    @Test
    void testCreateAccount_InvalidAccountType_Rejected() {
        Document invalidDoc = new Document()
                .append("username", "testuser")
                .append("email", "test@example.com")
                .append("password", "password123")
                .append("accountType", "INVALID")
                .append("version", 0)
                .append("boardIds", java.util.List.of())
                .append("postIds", java.util.List.of())
                .append("commentIds", java.util.List.of());

        assertThrows(MongoWriteException.class, () ->
                database.getCollection("accounts").insertOne(invalidDoc));
    }

    @Test
    void testCreatePost_EmptyContent_Rejected() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        Document creatorDoc = new Document()
                .append("_id", user.getId())
                .append("username", user.getUsername())
                .append("email", user.getEmail());
        Document ownerDoc = new Document()
                .append("_id", new ObjectId())
                .append("username", "emptypostowner")
                .append("email", "emptypostowner@example.com");
        Document boardDoc = new Document()
                .append("_id", new ObjectId())
                .append("name", "Test Board")
                .append("owner", ownerDoc);

        Document invalidDoc = new Document()
                .append("content", "")
                .append("creator", creatorDoc)
                .append("board", boardDoc)
                .append("version", 0)
                .append("comments", java.util.List.of())
                .append("reactions", java.util.List.of());

        assertThrows(MongoWriteException.class, () ->
                database.getCollection("posts").insertOne(invalidDoc));
    }

    @Test
    void testCreateBoard_EmptyName_Rejected() {
        Document ownerDoc = new Document()
                .append("_id", new ObjectId())
                .append("username", "owner")
                .append("email", "owner@example.com");
        Document invalidDoc = new Document()
                .append("name", "")
                .append("owner", ownerDoc)
                .append("version", 0)
                .append("members", java.util.List.of())
                .append("posts", java.util.List.of());

        assertThrows(MongoWriteException.class, () ->
                database.getCollection("boards").insertOne(invalidDoc));
    }

    @Test
    void testUniqueEmailConstraint_Enforced() {
        User user1 = new User("user1", "unique@example.com", "password123");
        accountRepository.create(user1);

        User user2 = new User("user2", "unique@example.com", "password456");
        assertThrows(IllegalArgumentException.class, () ->
                accountRepository.create(user2));
    }

    @Test
    void testValidAccount_Accepted() {
        Document validDoc = new Document()
                .append("username", "validuser")
                .append("email", "valid@example.com")
                .append("password", "password123")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boardIds", java.util.List.of())
                .append("postIds", java.util.List.of())
                .append("commentIds", java.util.List.of());

        assertDoesNotThrow(() ->
                database.getCollection("accounts").insertOne(validDoc));
    }

    @Test
    void testValidBoard_Accepted() {
        Document ownerDoc = new Document()
                .append("_id", new ObjectId())
                .append("username", "boardowner")
                .append("email", "boardowner@example.com");
        Document validDoc = new Document()
                .append("name", "Valid Board Name")
                .append("owner", ownerDoc)
                .append("version", 0)
                .append("members", java.util.List.of())
                .append("posts", java.util.List.of());

        assertDoesNotThrow(() ->
                database.getCollection("boards").insertOne(validDoc));
    }

    @Test
    void testValidPost_Accepted() {
        Document creatorDoc = new Document()
                .append("_id", new ObjectId())
                .append("username", "creator")
                .append("email", "creator@example.com");
        Document ownerDoc = new Document()
                .append("_id", new ObjectId())
                .append("username", "postboardowner")
                .append("email", "postboardowner@example.com");
        Document boardDoc = new Document()
                .append("_id", new ObjectId())
                .append("name", "Test Board")
                .append("owner", ownerDoc);

        Document validDoc = new Document()
                .append("content", "Valid content")
                .append("creator", creatorDoc)
                .append("board", boardDoc)
                .append("version", 0)
                .append("comments", java.util.List.of())
                .append("reactions", java.util.List.of());

        assertDoesNotThrow(() ->
                database.getCollection("posts").insertOne(validDoc));
    }
}
