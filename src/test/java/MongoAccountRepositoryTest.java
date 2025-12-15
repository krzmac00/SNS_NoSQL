import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.Account;
import org.example.Entities.Admin;
import org.example.Entities.User;
import org.example.Mappers.AccountMapper;
import org.example.Repositories.MongoAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MongoAccountRepositoryTest extends BaseMongoRepositoryTest {
    private MongoAccountRepository accountRepository;

    @BeforeEach
    void setUpRepository() {
        accountRepository = new MongoAccountRepository(database);
    }

    @Test
    void testCreateUser_Success() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        assertNotNull(user.getId());
        Account retrieved = accountRepository.getById(user.getId());
        assertNotNull(retrieved);
        assertEquals("test@example.com", retrieved.getEmail());
        assertEquals("testuser", retrieved.getUsername());
        assertInstanceOf(User.class, retrieved);
    }

    @Test
    void testCreateAdmin_Success() {
        Admin admin = new Admin("adminuser", "admin@example.com", "password123");
        accountRepository.create(admin);

        assertNotNull(admin.getId());
        Account retrieved = accountRepository.getById(admin.getId());
        assertNotNull(retrieved);
        assertEquals("admin@example.com", retrieved.getEmail());
        assertEquals("adminuser", retrieved.getUsername());
        assertInstanceOf(Admin.class, retrieved);
    }

    @Test
    void testCreateAccount_DuplicateEmail_Fails() {
        User user1 = new User("user1", "duplicate@example.com", "password123");
        accountRepository.create(user1);

        User user2 = new User("user2", "duplicate@example.com", "password456");
        assertThrows(IllegalArgumentException.class, () -> accountRepository.create(user2));
    }

    @Test
    void testGetById_ExistingAccount_ReturnsAccount() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        Account retrieved = accountRepository.getById(user.getId());
        assertNotNull(retrieved);
        assertEquals(user.getEmail(), retrieved.getEmail());
    }

    @Test
    void testGetById_NonExistent_ReturnsNull() {
        Account retrieved = accountRepository.getById(new ObjectId());
        assertNull(retrieved);
    }

    @Test
    void testGetByEmail_ExistingAccount_ReturnsAccount() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        Account retrieved = accountRepository.getByEmail("test@example.com");
        assertNotNull(retrieved);
        assertEquals(user.getId(), retrieved.getId());
    }

    @Test
    void testGetByUsername_ExistingAccount_ReturnsAccount() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        Account retrieved = accountRepository.getByUsername("testuser");
        assertNotNull(retrieved);
        assertEquals(user.getId(), retrieved.getId());
    }

    @Test
    void testGetAll_ReturnsAllAccounts() {
        User user = new User("user1", "user@example.com", "password123");
        Admin admin = new Admin("admin1", "admin@example.com", "password123");
        accountRepository.create(user);
        accountRepository.create(admin);

        List<Account> accounts = accountRepository.getAll();
        assertEquals(2, accounts.size());
    }

    @Test
    void testUpdate_Success() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        user.setEmail("updated@example.com");
        user.setUsername("updateduser");
        boolean updated = accountRepository.update(user);

        assertTrue(updated);
        Account retrieved = accountRepository.getById(user.getId());
        assertEquals("updated@example.com", retrieved.getEmail());
        assertEquals("updateduser", retrieved.getUsername());
        assertEquals(1, retrieved.getVersion());
    }

    @Test
    void testUpdate_OptimisticLockingConflict_Fails() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        // Simulate a concurrent update by setting wrong version
        user.setVersion(999);
        user.setEmail("updated@example.com");
        boolean updated = accountRepository.update(user);

        assertFalse(updated);
    }

    @Test
    void testDelete_Success() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        boolean deleted = accountRepository.delete(user.getId());
        assertTrue(deleted);

        Account retrieved = accountRepository.getById(user.getId());
        assertNull(retrieved);
    }

    @Test
    void testUserToDocument_CorrectStructure() {
        User user = new User("testuser", "test@example.com", "password123");
        user.setId(new ObjectId());

        Document doc = AccountMapper.toDocument(user);

        assertEquals("testuser", doc.getString("username"));
        assertEquals("test@example.com", doc.getString("email"));
        assertEquals("password123", doc.getString("password"));
        assertEquals("USER", doc.getString("accountType"));
        assertEquals(0, doc.getInteger("version"));
        assertNotNull(doc.getList("boardIds", ObjectId.class));
        assertNotNull(doc.getList("postIds", ObjectId.class));
        assertNotNull(doc.getList("commentIds", ObjectId.class));
    }

    @Test
    void testDocumentToUser_CorrectMapping() {
        Document doc = new Document()
                .append("_id", new ObjectId())
                .append("username", "testuser")
                .append("email", "test@example.com")
                .append("password", "password123")
                .append("accountType", "USER")
                .append("version", 0)
                .append("boardIds", List.of())
                .append("postIds", List.of())
                .append("commentIds", List.of());

        Account account = AccountMapper.fromDocument(doc);

        assertInstanceOf(User.class, account);
        assertEquals("testuser", account.getUsername());
        assertEquals("test@example.com", account.getEmail());
        assertEquals("USER", account.getAccountType());
    }

    @Test
    void testAdminToDocument_CorrectStructure() {
        Admin admin = new Admin("adminuser", "admin@example.com", "password123");
        admin.setId(new ObjectId());

        Document doc = AccountMapper.toDocument(admin);

        assertEquals("adminuser", doc.getString("username"));
        assertEquals("admin@example.com", doc.getString("email"));
        assertEquals("ADMIN", doc.getString("accountType"));
    }

    @Test
    void testDocumentToAdmin_CorrectMapping() {
        Document doc = new Document()
                .append("_id", new ObjectId())
                .append("username", "adminuser")
                .append("email", "admin@example.com")
                .append("password", "password123")
                .append("accountType", "ADMIN")
                .append("version", 0)
                .append("boardIds", List.of())
                .append("postIds", List.of())
                .append("commentIds", List.of());

        Account account = AccountMapper.fromDocument(doc);

        assertInstanceOf(Admin.class, account);
        assertEquals("ADMIN", account.getAccountType());
    }

    @Test
    void testAccountType_CorrectDiscriminator() {
        User user = new User("user1", "user@example.com", "password123");
        Admin admin = new Admin("admin1", "admin@example.com", "password123");

        assertEquals("USER", user.getAccountType());
        assertEquals("ADMIN", admin.getAccountType());
    }

    @Test
    void testAddBoardIdToAccount_Success() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        ObjectId boardId = new ObjectId();
        boolean added = accountRepository.addBoardIdToAccount(user.getId(), boardId);

        assertTrue(added);
        Account retrieved = accountRepository.getById(user.getId());
        assertTrue(retrieved.getBoardIds().contains(boardId));
    }

    @Test
    void testRemoveBoardIdFromAccount_Success() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        ObjectId boardId = new ObjectId();
        accountRepository.addBoardIdToAccount(user.getId(), boardId);

        boolean removed = accountRepository.removeBoardIdFromAccount(user.getId(), boardId);
        assertTrue(removed);

        Account retrieved = accountRepository.getById(user.getId());
        assertFalse(retrieved.getBoardIds().contains(boardId));
    }
}
