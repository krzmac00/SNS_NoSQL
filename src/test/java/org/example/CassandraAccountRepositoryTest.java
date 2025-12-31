package org.example;

import org.example.Entities.Account;
import org.example.Repositories.CassandraAccountRepository;
import org.junit.jupiter.api.*;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CassandraAccountRepository Integration Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CassandraAccountRepositoryTest extends BaseCassandraRepositoryTest {

    private static CassandraAccountRepository repository;

    @BeforeAll
    static void setUpRepository() {
        repository = new CassandraAccountRepository(session);
    }

    @BeforeEach
    void cleanUp() {
        truncateAllTables();
    }

    @Nested
    @DisplayName("Create Operations")
    class CreateOperationsTest {

        @Test
        @DisplayName("create should persist account and allow retrieval by ID")
        void createShouldPersistAccountAndAllowRetrievalById() {
            // Given
            Account account = new Account("testuser", "test@example.com", "password123", false);

            // When
            repository.create(account);

            // Then
            Account retrieved = repository.getById(account.getId());
            assertThat(retrieved).isNotNull();
            assertThat(retrieved.getUsername()).isEqualTo("testuser");
            assertThat(retrieved.getEmail()).isEqualTo("test@example.com");
            assertThat(retrieved.getAccountType()).isEqualTo("USER");
        }

        @Test
        @DisplayName("create should allow retrieval by email")
        void createShouldAllowRetrievalByEmail() {
            // Given
            Account account = new Account("testuser", "test@example.com", "password123", false);

            // When
            repository.create(account);

            // Then
            Account retrieved = repository.getByEmail("test@example.com");
            assertThat(retrieved).isNotNull();
            assertThat(retrieved.getId()).isEqualTo(account.getId());
            assertThat(retrieved.getUsername()).isEqualTo("testuser");
        }

        @Test
        @DisplayName("create should persist admin account correctly")
        void createShouldPersistAdminAccountCorrectly() {
            // Given
            Account admin = new Account("admin", "admin@example.com", "adminpass", true);

            // When
            repository.create(admin);

            // Then
            Account retrieved = repository.getById(admin.getId());
            assertThat(retrieved).isNotNull();
            assertThat(retrieved.isAdmin()).isTrue();
            assertThat(retrieved.getAccountType()).isEqualTo("ADMIN");
        }

        @Test
        @DisplayName("create should generate UUID if not set")
        void createShouldGenerateUuidIfNotSet() {
            // Given
            Account account = new Account();
            account.setUsername("noId");
            account.setEmail("noid@example.com");
            account.setPassword("pass");
            account.setAccountType("USER");

            // When
            repository.create(account);

            // Then
            assertThat(account.getId()).isNotNull();
            Account retrieved = repository.getById(account.getId());
            assertThat(retrieved).isNotNull();
        }

        @Test
        @DisplayName("create should initialize empty collections if null")
        void createShouldInitializeEmptyCollectionsIfNull() {
            // Given
            Account account = new Account();
            account.setUsername("user");
            account.setEmail("user@example.com");
            account.setPassword("pass");
            account.setAccountType("USER");
            account.setBoardIds(null);
            account.setPostIds(null);
            account.setCommentIds(null);

            // When
            repository.create(account);

            // Then
            Account retrieved = repository.getById(account.getId());
            assertThat(retrieved.getBoardIds()).isNotNull();
            assertThat(retrieved.getPostIds()).isNotNull();
            assertThat(retrieved.getCommentIds()).isNotNull();
        }
    }

    @Nested
    @DisplayName("Read Operations")
    class ReadOperationsTest {

        @Test
        @DisplayName("getById should return null for non-existent account")
        void getByIdShouldReturnNullForNonExistentAccount() {
            // Given
            UUID nonExistentId = UUID.randomUUID();

            // When
            Account result = repository.getById(nonExistentId);

            // Then
            assertThat(result).isNull();
        }

        @Test
        @DisplayName("getByEmail should return null for non-existent email")
        void getByEmailShouldReturnNullForNonExistentEmail() {
            // When
            Account result = repository.getByEmail("nonexistent@example.com");

            // Then
            assertThat(result).isNull();
        }

        @Test
        @DisplayName("getAll should return empty list when no accounts exist")
        void getAllShouldReturnEmptyListWhenNoAccountsExist() {
            // When
            List<Account> result = repository.getAll();

            // Then
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("getAll should return all accounts")
        void getAllShouldReturnAllAccounts() {
            // Given
            Account account1 = new Account("user1", "user1@example.com", "pass1", false);
            Account account2 = new Account("user2", "user2@example.com", "pass2", false);
            Account account3 = new Account("admin", "admin@example.com", "pass3", true);
            repository.create(account1);
            repository.create(account2);
            repository.create(account3);

            // When
            List<Account> result = repository.getAll();

            // Then
            assertThat(result).hasSize(3);
            assertThat(result).extracting(Account::getUsername)
                    .containsExactlyInAnyOrder("user1", "user2", "admin");
        }
    }

    @Nested
    @DisplayName("Update Operations")
    class UpdateOperationsTest {

        @Test
        @DisplayName("update should modify account data")
        void updateShouldModifyAccountData() {
            // Given
            Account account = new Account("original", "original@example.com", "pass", false);
            repository.create(account);

            // When
            account.setUsername("updated");
            account.setPassword("newpassword");
            boolean result = repository.update(account);

            // Then
            assertThat(result).isTrue();
            Account retrieved = repository.getById(account.getId());
            assertThat(retrieved.getUsername()).isEqualTo("updated");
            assertThat(retrieved.getPassword()).isEqualTo("newpassword");
        }

        @Test
        @DisplayName("update should increment version")
        void updateShouldIncrementVersion() {
            // Given
            Account account = new Account("user", "user@example.com", "pass", false);
            repository.create(account);
            int initialVersion = account.getVersion();

            // When
            account.setUsername("updated");
            repository.update(account);

            // Then
            Account retrieved = repository.getById(account.getId());
            assertThat(retrieved.getVersion()).isEqualTo(initialVersion + 1);
        }

        @Test
        @DisplayName("update should handle email change")
        void updateShouldHandleEmailChange() {
            // Given
            Account account = new Account("user", "old@example.com", "pass", false);
            repository.create(account);

            // When
            account.setEmail("new@example.com");
            boolean result = repository.update(account);

            // Then
            assertThat(result).isTrue();

            // Old email should not find account
            Account oldEmail = repository.getByEmail("old@example.com");
            assertThat(oldEmail).isNull();

            // New email should find account
            Account newEmail = repository.getByEmail("new@example.com");
            assertThat(newEmail).isNotNull();
            assertThat(newEmail.getId()).isEqualTo(account.getId());
        }

        @Test
        @DisplayName("update should return false for non-existent account")
        void updateShouldReturnFalseForNonExistentAccount() {
            // Given
            Account account = new Account("ghost", "ghost@example.com", "pass", false);
            // Note: not created in repository

            // When
            boolean result = repository.update(account);

            // Then
            assertThat(result).isFalse();
        }
    }

    @Nested
    @DisplayName("Delete Operations")
    class DeleteOperationsTest {

        @Test
        @DisplayName("delete should remove account from both tables")
        void deleteShouldRemoveAccountFromBothTables() {
            // Given
            Account account = new Account("toDelete", "delete@example.com", "pass", false);
            repository.create(account);

            // When
            boolean result = repository.delete(account.getId());

            // Then
            assertThat(result).isTrue();
            assertThat(repository.getById(account.getId())).isNull();
            assertThat(repository.getByEmail("delete@example.com")).isNull();
        }

        @Test
        @DisplayName("delete should return false for non-existent account")
        void deleteShouldReturnFalseForNonExistentAccount() {
            // Given
            UUID nonExistentId = UUID.randomUUID();

            // When
            boolean result = repository.delete(nonExistentId);

            // Then
            assertThat(result).isFalse();
        }
    }

    @Nested
    @DisplayName("Board ID Management")
    class BoardIdManagementTest {

        @Test
        @DisplayName("addBoardIdToAccount should add board ID to account")
        void addBoardIdToAccountShouldAddBoardId() {
            // Given
            Account account = new Account("user", "user@example.com", "pass", false);
            repository.create(account);
            UUID boardId = UUID.randomUUID();

            // When
            repository.addBoardIdToAccount(account.getId(), boardId);

            // Then
            Account retrieved = repository.getById(account.getId());
            assertThat(retrieved.getBoardIds()).contains(boardId);

            // Also verify in email table
            Account byEmail = repository.getByEmail(account.getEmail());
            assertThat(byEmail.getBoardIds()).contains(boardId);
        }

        @Test
        @DisplayName("removeBoardIdFromAccount should remove board ID")
        void removeBoardIdFromAccountShouldRemoveBoardId() {
            // Given
            Account account = new Account("user", "user@example.com", "pass", false);
            UUID boardId = UUID.randomUUID();
            account.addBoardId(boardId);
            repository.create(account);

            // When
            repository.removeBoardIdFromAccount(account.getId(), boardId);

            // Then
            Account retrieved = repository.getById(account.getId());
            assertThat(retrieved.getBoardIds()).doesNotContain(boardId);

            // Also verify in email table
            Account byEmail = repository.getByEmail(account.getEmail());
            assertThat(byEmail.getBoardIds()).doesNotContain(boardId);
        }

        @Test
        @DisplayName("multiple board IDs should be stored correctly")
        void multipleBoardIdsShouldBeStoredCorrectly() {
            // Given
            Account account = new Account("user", "user@example.com", "pass", false);
            repository.create(account);
            UUID boardId1 = UUID.randomUUID();
            UUID boardId2 = UUID.randomUUID();
            UUID boardId3 = UUID.randomUUID();

            // When
            repository.addBoardIdToAccount(account.getId(), boardId1);
            repository.addBoardIdToAccount(account.getId(), boardId2);
            repository.addBoardIdToAccount(account.getId(), boardId3);

            // Then
            Account retrieved = repository.getById(account.getId());
            assertThat(retrieved.getBoardIds()).containsExactlyInAnyOrder(boardId1, boardId2, boardId3);
        }
    }

    @Nested
    @DisplayName("Denormalization Consistency")
    class DenormalizationConsistencyTest {

        @Test
        @DisplayName("data should be consistent between accounts and accounts_by_email tables")
        void dataShouldBeConsistentBetweenTables() {
            // Given
            Account account = new Account("user", "user@example.com", "pass", false);
            account.addBoardId(UUID.randomUUID());
            account.addPostId(UUID.randomUUID());
            repository.create(account);

            // When
            Account byId = repository.getById(account.getId());
            Account byEmail = repository.getByEmail(account.getEmail());

            // Then
            assertThat(byId.getId()).isEqualTo(byEmail.getId());
            assertThat(byId.getUsername()).isEqualTo(byEmail.getUsername());
            assertThat(byId.getEmail()).isEqualTo(byEmail.getEmail());
            assertThat(byId.getAccountType()).isEqualTo(byEmail.getAccountType());
            assertThat(byId.getBoardIds()).containsExactlyInAnyOrderElementsOf(byEmail.getBoardIds());
            assertThat(byId.getPostIds()).containsExactlyInAnyOrderElementsOf(byEmail.getPostIds());
        }

        @Test
        @DisplayName("update should maintain consistency between tables")
        void updateShouldMaintainConsistencyBetweenTables() {
            // Given
            Account account = new Account("user", "user@example.com", "pass", false);
            repository.create(account);

            // When
            account.setUsername("updatedUser");
            account.setPassword("newPass");
            repository.update(account);

            // Then
            Account byId = repository.getById(account.getId());
            Account byEmail = repository.getByEmail(account.getEmail());

            assertThat(byId.getUsername()).isEqualTo("updatedUser");
            assertThat(byEmail.getUsername()).isEqualTo("updatedUser");
            assertThat(byId.getPassword()).isEqualTo("newPass");
            assertThat(byEmail.getPassword()).isEqualTo("newPass");
        }
    }
}
