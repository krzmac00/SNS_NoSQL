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
                .append("email", "invalid-email")
                .append("password", "password123")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boards", java.util.List.of());

        assertThrows(MongoWriteException.class, () ->
                database.getCollection("accounts").insertOne(invalidDoc));
    }

    @Test
    void testCreateAccount_ShortPassword_Rejected() {
        Document invalidDoc = new Document()
                .append("email", "test@example.com")
                .append("password", "short")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boards", java.util.List.of());

        assertThrows(MongoWriteException.class, () ->
                database.getCollection("accounts").insertOne(invalidDoc));
    }

    @Test
    void testCreateAccount_InvalidAccountType_Rejected() {
        Document invalidDoc = new Document()
                .append("email", "test@example.com")
                .append("password", "password123")
                .append("accountType", "INVALID")
                .append("version", 0)
                .append("boards", java.util.List.of());

        assertThrows(MongoWriteException.class, () ->
                database.getCollection("accounts").insertOne(invalidDoc));
    }

    @Test
    void testCreatePost_EmptyContent_Rejected() {
        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        Document creatorDoc = new Document()
                .append("_id", user.getId())
                .append("email", user.getEmail())
                .append("password", user.getPassword())
                .append("accountType", "USER")
                .append("version", 0)
                .append("boards", java.util.List.of());
        Document ownerDoc = new Document()
                .append("_id", new ObjectId())
                .append("email", "emptypostowner@example.com")
                .append("password", "password123")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boards", java.util.List.of());
        Document boardDoc = new Document()
                .append("_id", new ObjectId())
                .append("name", "Test Board")
                .append("owner", ownerDoc)
                .append("version", 0)
                .append("members", java.util.List.of());

        Document invalidDoc = new Document()
                .append("content", "")
                .append("creator", creatorDoc)
                .append("board", boardDoc)
                .append("version", 0)
                .append("comments", java.util.List.of());

        assertThrows(MongoWriteException.class, () ->
                database.getCollection("posts").insertOne(invalidDoc));
    }

    @Test
    void testCreateBoard_EmptyName_Rejected() {
        Document ownerDoc = new Document()
                .append("_id", new ObjectId())
                .append("email", "owner@example.com")
                .append("password", "password123")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boards", java.util.List.of());
        Document invalidDoc = new Document()
                .append("name", "")
                .append("owner", ownerDoc)
                .append("version", 0)
                .append("members", java.util.List.of());

        assertThrows(MongoWriteException.class, () ->
                database.getCollection("boards").insertOne(invalidDoc));
    }

    @Test
    void testUniqueEmailConstraint_Enforced() {
        User user1 = new User("unique@example.com", "password123");
        accountRepository.create(user1);

        User user2 = new User("unique@example.com", "password456");
        assertThrows(IllegalArgumentException.class, () ->
                accountRepository.create(user2));
    }

    @Test
    void testValidAccount_Accepted() {
        Document validDoc = new Document()
                .append("email", "valid@example.com")
                .append("password", "password123")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boards", java.util.List.of());

        assertDoesNotThrow(() ->
                database.getCollection("accounts").insertOne(validDoc));
    }

    @Test
    void testValidBoard_Accepted() {
        Document ownerDoc = new Document()
                .append("_id", new ObjectId())
                .append("email", "boardowner@example.com")
                .append("password", "password123")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boards", java.util.List.of());
        Document validDoc = new Document()
                .append("name", "Valid Board Name")
                .append("owner", ownerDoc)
                .append("version", 0)
                .append("members", java.util.List.of());

        assertDoesNotThrow(() ->
                database.getCollection("boards").insertOne(validDoc));
    }

    @Test
    void testValidPost_Accepted() {
        Document creatorDoc = new Document()
                .append("_id", new ObjectId())
                .append("email", "creator@example.com")
                .append("password", "password123")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boards", java.util.List.of());
        Document ownerDoc = new Document()
                .append("_id", new ObjectId())
                .append("email", "postboardowner@example.com")
                .append("password", "password123")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boards", java.util.List.of());
        Document boardDoc = new Document()
                .append("_id", new ObjectId())
                .append("name", "Test Board")
                .append("owner", ownerDoc)
                .append("version", 0)
                .append("members", java.util.List.of());

        Document validDoc = new Document()
                .append("content", "Valid content")
                .append("creator", creatorDoc)
                .append("board", boardDoc)
                .append("version", 0)
                .append("comments", java.util.List.of());

        assertDoesNotThrow(() ->
                database.getCollection("posts").insertOne(validDoc));
    }
}
