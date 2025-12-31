package org.example;

import com.datastax.oss.driver.api.core.cql.Row;
import com.datastax.oss.driver.api.core.cql.SimpleStatement;
import org.example.Entities.*;
import org.example.Repositories.CassandraAccountRepository;
import org.example.Repositories.CassandraBoardRepository;
import org.example.Repositories.CassandraPostRepository;
import org.junit.jupiter.api.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Data Model Mapping Validation Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DataModelMappingTest extends BaseCassandraRepositoryTest {

    private static CassandraAccountRepository accountRepository;
    private static CassandraBoardRepository boardRepository;
    private static CassandraPostRepository postRepository;

    @BeforeAll
    static void setUpRepository() {
        accountRepository = new CassandraAccountRepository(session);
        boardRepository = new CassandraBoardRepository(session);
        postRepository = new CassandraPostRepository(session);
    }

    @BeforeEach
    void cleanUp() {
        truncateAllTables();
    }

    @Nested
    @DisplayName("Account Table Mapping")
    class AccountTableMappingTest {

        @Test
        @DisplayName("Account entity should map to accounts table correctly")
        void accountEntityShouldMapToAccountsTableCorrectly() {
            // Given
            Account account = new Account("testuser", "test@example.com", "password123", false);
            account.addBoardId(UUID.randomUUID());
            account.addPostId(UUID.randomUUID());
            accountRepository.create(account);

            // When - Query directly from database
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT * FROM " + KEYSPACE + ".accounts WHERE id = ?",
                            account.getId()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getUuid("id")).isEqualTo(account.getId());
            assertThat(row.getString("username")).isEqualTo("testuser");
            assertThat(row.getString("email")).isEqualTo("test@example.com");
            assertThat(row.getString("password")).isEqualTo("password123");
            assertThat(row.getString("account_type")).isEqualTo("USER");
            assertThat(row.getInstant("created_at")).isNotNull();
            assertThat(row.getInt("version")).isEqualTo(0);
            assertThat(row.getSet("board_ids", UUID.class)).hasSize(1);
            assertThat(row.getSet("post_ids", UUID.class)).hasSize(1);
        }

        @Test
        @DisplayName("AccountByEmail entity should map to accounts_by_email table correctly")
        void accountByEmailEntityShouldMapCorrectly() {
            // Given
            Account account = new Account("testuser", "test@example.com", "password123", true);
            accountRepository.create(account);

            // When - Query directly from database
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT * FROM " + KEYSPACE + ".accounts_by_email WHERE email = ?",
                            account.getEmail()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getString("email")).isEqualTo("test@example.com");
            assertThat(row.getUuid("id")).isEqualTo(account.getId());
            assertThat(row.getString("username")).isEqualTo("testuser");
            assertThat(row.getString("account_type")).isEqualTo("ADMIN");
        }

        @Test
        @DisplayName("Account type discriminator should store ADMIN correctly")
        void accountTypeDiscriminatorShouldStoreAdminCorrectly() {
            // Given
            Account admin = new Account("admin", "admin@example.com", "pass", true);
            accountRepository.create(admin);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT account_type FROM " + KEYSPACE + ".accounts WHERE id = ?",
                            admin.getId()
                    )).one();

            // Then
            assertThat(row.getString("account_type")).isEqualTo("ADMIN");
        }

        @Test
        @DisplayName("Account type discriminator should store USER correctly")
        void accountTypeDiscriminatorShouldStoreUserCorrectly() {
            // Given
            Account user = new Account("user", "user@example.com", "pass", false);
            accountRepository.create(user);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT account_type FROM " + KEYSPACE + ".accounts WHERE id = ?",
                            user.getId()
                    )).one();

            // Then
            assertThat(row.getString("account_type")).isEqualTo("USER");
        }

        @Test
        @DisplayName("Account UUID sets should be stored correctly")
        void accountUuidSetsShouldBeStoredCorrectly() {
            // Given
            Account account = new Account("user", "user@example.com", "pass", false);
            UUID boardId1 = UUID.randomUUID();
            UUID boardId2 = UUID.randomUUID();
            UUID postId = UUID.randomUUID();
            UUID commentId = UUID.randomUUID();

            account.addBoardId(boardId1);
            account.addBoardId(boardId2);
            account.addPostId(postId);
            account.addCommentId(commentId);
            accountRepository.create(account);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT board_ids, post_ids, comment_ids FROM " + KEYSPACE + ".accounts WHERE id = ?",
                            account.getId()
                    )).one();

            // Then
            Set<UUID> boardIds = row.getSet("board_ids", UUID.class);
            Set<UUID> postIds = row.getSet("post_ids", UUID.class);
            Set<UUID> commentIds = row.getSet("comment_ids", UUID.class);

            assertThat(boardIds).containsExactlyInAnyOrder(boardId1, boardId2);
            assertThat(postIds).containsExactly(postId);
            assertThat(commentIds).containsExactly(commentId);
        }
    }

    @Nested
    @DisplayName("Board Table Mapping")
    class BoardTableMappingTest {

        @Test
        @DisplayName("Board entity should map to boards table correctly")
        void boardEntityShouldMapToBoardsTableCorrectly() {
            // Given
            Account owner = new Account("owner", "owner@example.com", "pass", true);
            accountRepository.create(owner);
            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT * FROM " + KEYSPACE + ".boards WHERE id = ?",
                            board.getId()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getUuid("id")).isEqualTo(board.getId());
            assertThat(row.getString("name")).isEqualTo("Test Board");
            assertThat(row.getUuid("owner_id")).isEqualTo(owner.getId());
            assertThat(row.getString("owner_username")).isEqualTo("owner");
            assertThat(row.getString("owner_email")).isEqualTo("owner@example.com");
            assertThat(row.getInstant("created_at")).isNotNull();
            assertThat(row.getInt("version")).isEqualTo(0);
        }

        @Test
        @DisplayName("BoardMember entity should map to board_members table correctly")
        void boardMemberEntityShouldMapCorrectly() {
            // Given
            Account owner = new Account("owner", "owner@example.com", "pass", true);
            Account member = new Account("member", "member@example.com", "pass", false);
            accountRepository.create(owner);
            accountRepository.create(member);

            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            // Truncate to milliseconds as Cassandra only stores millisecond precision
            Instant joinedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
            BoardMember boardMember = BoardMember.fromAccount(board.getId(), member, joinedAt);
            boardRepository.addMember(board.getId(), boardMember);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT * FROM " + KEYSPACE + ".board_members WHERE board_id = ? AND account_id = ?",
                            board.getId(), member.getId()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getUuid("board_id")).isEqualTo(board.getId());
            assertThat(row.getUuid("account_id")).isEqualTo(member.getId());
            assertThat(row.getString("account_username")).isEqualTo("member");
            assertThat(row.getString("account_email")).isEqualTo("member@example.com");
            assertThat(row.getInstant("joined_at")).isEqualTo(joinedAt);
        }
    }

    @Nested
    @DisplayName("Post Table Mapping")
    class PostTableMappingTest {

        @Test
        @DisplayName("Post entity should map to posts table correctly")
        void postEntityShouldMapToPostsTableCorrectly() {
            // Given
            Account creator = new Account("creator", "creator@example.com", "pass", false);
            Account owner = new Account("owner", "owner@example.com", "pass", true);
            accountRepository.create(creator);
            accountRepository.create(owner);

            Board board = new Board("Test Board", owner);
            boardRepository.create(board);
            boardRepository.addMember(board.getId(), BoardMember.fromAccount(board.getId(), creator, Instant.now()));

            Post post = new Post("Test content", creator, board);
            postRepository.create(post);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT * FROM " + KEYSPACE + ".posts WHERE id = ?",
                            post.getId()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getUuid("id")).isEqualTo(post.getId());
            assertThat(row.getString("content")).isEqualTo("Test content");
            assertThat(row.getUuid("creator_id")).isEqualTo(creator.getId());
            assertThat(row.getString("creator_username")).isEqualTo("creator");
            assertThat(row.getString("creator_email")).isEqualTo("creator@example.com");
            assertThat(row.getUuid("board_id")).isEqualTo(board.getId());
            assertThat(row.getString("board_name")).isEqualTo("Test Board");
            assertThat(row.getUuid("board_owner_id")).isEqualTo(owner.getId());
            assertThat(row.getString("board_owner_username")).isEqualTo("owner");
            assertThat(row.getString("board_owner_email")).isEqualTo("owner@example.com");
        }

        @Test
        @DisplayName("Post should be stored in posts_by_board table")
        void postShouldBeStoredInPostsByBoardTable() {
            // Given
            Account creator = new Account("creator", "creator@example.com", "pass", false);
            Account owner = new Account("owner", "owner@example.com", "pass", true);
            accountRepository.create(creator);
            accountRepository.create(owner);

            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            Post post = new Post("Test content", creator, board);
            postRepository.create(post);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT * FROM " + KEYSPACE + ".posts_by_board WHERE board_id = ?",
                            board.getId()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getUuid("board_id")).isEqualTo(board.getId());
            assertThat(row.getUuid("id")).isEqualTo(post.getId());
            assertThat(row.getString("content")).isEqualTo("Test content");
            assertThat(row.getUuid("creator_id")).isEqualTo(creator.getId());
        }

        @Test
        @DisplayName("Post should be stored in posts_by_creator table")
        void postShouldBeStoredInPostsByCreatorTable() {
            // Given
            Account creator = new Account("creator", "creator@example.com", "pass", false);
            Account owner = new Account("owner", "owner@example.com", "pass", true);
            accountRepository.create(creator);
            accountRepository.create(owner);

            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            Post post = new Post("Test content", creator, board);
            postRepository.create(post);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT * FROM " + KEYSPACE + ".posts_by_creator WHERE creator_id = ?",
                            creator.getId()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getUuid("creator_id")).isEqualTo(creator.getId());
            assertThat(row.getUuid("id")).isEqualTo(post.getId());
            assertThat(row.getString("content")).isEqualTo("Test content");
            assertThat(row.getUuid("board_id")).isEqualTo(board.getId());
        }
    }

    @Nested
    @DisplayName("Comment Table Mapping")
    class CommentTableMappingTest {

        @Test
        @DisplayName("Comment entity should map to comments table correctly")
        void commentEntityShouldMapToCommentsTableCorrectly() {
            // Given
            Account creator = new Account("creator", "creator@example.com", "pass", false);
            Account owner = new Account("owner", "owner@example.com", "pass", true);
            accountRepository.create(creator);
            accountRepository.create(owner);

            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            Post post = new Post("Test post", creator, board);
            postRepository.create(post);

            Comment comment = new Comment(post.getId(), "Test comment", creator);
            postRepository.addComment(post.getId(), comment);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT * FROM " + KEYSPACE + ".comments WHERE post_id = ?",
                            post.getId()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getUuid("post_id")).isEqualTo(post.getId());
            assertThat(row.getUuid("id")).isEqualTo(comment.getId());
            assertThat(row.getString("content")).isEqualTo("Test comment");
            assertThat(row.getUuid("creator_id")).isEqualTo(creator.getId());
            assertThat(row.getString("creator_username")).isEqualTo("creator");
            assertThat(row.getString("creator_email")).isEqualTo("creator@example.com");
            assertThat(row.getInstant("created_at")).isNotNull();
        }
    }

    @Nested
    @DisplayName("Timestamp Mapping")
    class TimestampMappingTest {

        @Test
        @DisplayName("Instant should be stored as TIMESTAMP in database")
        void instantShouldBeStoredAsTimestamp() {
            // Given
            Account account = new Account("user", "user@example.com", "pass", false);
            // Truncate to millis as Cassandra only stores millisecond precision
            Instant beforeCreate = Instant.now().truncatedTo(ChronoUnit.MILLIS);
            accountRepository.create(account);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT created_at FROM " + KEYSPACE + ".accounts WHERE id = ?",
                            account.getId()
                    )).one();

            // Then
            Instant storedInstant = row.getInstant("created_at");
            assertThat(storedInstant).isNotNull();
            assertThat(storedInstant).isAfterOrEqualTo(beforeCreate);
        }

        @Test
        @DisplayName("Post createdAt should be stored correctly")
        void postCreatedAtShouldBeStoredCorrectly() {
            // Given
            Account creator = new Account("creator", "creator@example.com", "pass", false);
            Account owner = new Account("owner", "owner@example.com", "pass", true);
            accountRepository.create(creator);
            accountRepository.create(owner);

            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            // Truncate to millis as Cassandra only stores millisecond precision
            Instant beforeCreate = Instant.now().truncatedTo(ChronoUnit.MILLIS);
            Post post = new Post("Test content", creator, board);
            postRepository.create(post);

            // When
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT created_at FROM " + KEYSPACE + ".posts WHERE id = ?",
                            post.getId()
                    )).one();

            // Then
            Instant storedInstant = row.getInstant("created_at");
            assertThat(storedInstant).isNotNull();
            assertThat(storedInstant).isAfterOrEqualTo(beforeCreate);
        }
    }

    @Nested
    @DisplayName("Version Mapping")
    class VersionMappingTest {

        @Test
        @DisplayName("Version should increment on update")
        void versionShouldIncrementOnUpdate() {
            // Given
            Account account = new Account("user", "user@example.com", "pass", false);
            accountRepository.create(account);

            // When - Update multiple times
            account.setUsername("updated1");
            accountRepository.update(account);

            account.setUsername("updated2");
            accountRepository.update(account);

            // Then
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT version FROM " + KEYSPACE + ".accounts WHERE id = ?",
                            account.getId()
                    )).one();

            assertThat(row.getInt("version")).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("Primary Key Mapping")
    class PrimaryKeyMappingTest {

        @Test
        @DisplayName("Account should use UUID as partition key")
        void accountShouldUseUuidAsPartitionKey() {
            // Given
            Account account = new Account("user", "user@example.com", "pass", false);
            accountRepository.create(account);

            // When - Query by partition key should work
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT id FROM " + KEYSPACE + ".accounts WHERE id = ?",
                            account.getId()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getUuid("id")).isEqualTo(account.getId());
        }

        @Test
        @DisplayName("PostByBoard should use composite primary key")
        void postByBoardShouldUseCompositePrimaryKey() {
            // Given
            Account creator = new Account("creator", "creator@example.com", "pass", false);
            Account owner = new Account("owner", "owner@example.com", "pass", true);
            accountRepository.create(creator);
            accountRepository.create(owner);

            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            Post post = new Post("Test content", creator, board);
            postRepository.create(post);

            // Cassandra stores millisecond precision, so truncate for query
            Instant truncatedCreatedAt = post.getCreatedAt().truncatedTo(ChronoUnit.MILLIS);

            // When - Query by partition key (board_id) and clustering columns
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT * FROM " + KEYSPACE + ".posts_by_board WHERE board_id = ? AND created_at = ? AND id = ?",
                            board.getId(), truncatedCreatedAt, post.getId()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getUuid("board_id")).isEqualTo(board.getId());
            assertThat(row.getInstant("created_at")).isEqualTo(truncatedCreatedAt);
            assertThat(row.getUuid("id")).isEqualTo(post.getId());
        }

        @Test
        @DisplayName("BoardMember should use composite primary key")
        void boardMemberShouldUseCompositePrimaryKey() {
            // Given
            Account owner = new Account("owner", "owner@example.com", "pass", true);
            Account member = new Account("member", "member@example.com", "pass", false);
            accountRepository.create(owner);
            accountRepository.create(member);

            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            BoardMember boardMember = BoardMember.fromAccount(board.getId(), member, Instant.now());
            boardRepository.addMember(board.getId(), boardMember);

            // When - Query by composite primary key
            Row row = session.execute(
                    SimpleStatement.newInstance(
                            "SELECT * FROM " + KEYSPACE + ".board_members WHERE board_id = ? AND account_id = ?",
                            board.getId(), member.getId()
                    )).one();

            // Then
            assertThat(row).isNotNull();
            assertThat(row.getUuid("board_id")).isEqualTo(board.getId());
            assertThat(row.getUuid("account_id")).isEqualTo(member.getId());
        }
    }
}
