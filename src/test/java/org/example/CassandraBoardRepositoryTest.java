package org.example;

import org.example.Entities.Account;
import org.example.Entities.Board;
import org.example.Entities.BoardMember;
import org.example.Repositories.CassandraAccountRepository;
import org.example.Repositories.CassandraBoardRepository;
import org.junit.jupiter.api.*;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CassandraBoardRepository Integration Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CassandraBoardRepositoryTest extends BaseCassandraRepositoryTest {

    private static CassandraBoardRepository boardRepository;
    private static CassandraAccountRepository accountRepository;

    @BeforeAll
    static void setUpRepository() {
        boardRepository = new CassandraBoardRepository(session);
        accountRepository = new CassandraAccountRepository(session);
    }

    @BeforeEach
    void cleanUp() {
        truncateAllTables();
    }

    private Account createAndSaveAccount(String username, String email, boolean isAdmin) {
        Account account = new Account(username, email, "password", isAdmin);
        accountRepository.create(account);
        return account;
    }

    @Nested
    @DisplayName("Create Operations")
    class CreateOperationsTest {

        @Test
        @DisplayName("create should persist board and allow retrieval by ID")
        void createShouldPersistBoardAndAllowRetrievalById() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = new Board("Test Board", owner);

            // When
            boardRepository.create(board);

            // Then
            Board retrieved = boardRepository.getById(board.getId());
            assertThat(retrieved).isNotNull();
            assertThat(retrieved.getName()).isEqualTo("Test Board");
            assertThat(retrieved.getOwnerId()).isEqualTo(owner.getId());
            assertThat(retrieved.getOwnerUsername()).isEqualTo("owner");
            assertThat(retrieved.getOwnerEmail()).isEqualTo("owner@example.com");
        }

        @Test
        @DisplayName("create should generate UUID if not set")
        void createShouldGenerateUuidIfNotSet() {
            // Given
            Board board = new Board();
            board.setName("No ID Board");
            board.setOwnerId(UUID.randomUUID());

            // When
            boardRepository.create(board);

            // Then
            assertThat(board.getId()).isNotNull();
            Board retrieved = boardRepository.getById(board.getId());
            assertThat(retrieved).isNotNull();
        }

        @Test
        @DisplayName("create should persist owner denormalized data")
        void createShouldPersistOwnerDenormalizedData() {
            // Given
            Account owner = createAndSaveAccount("boardowner", "boardowner@test.com", true);
            Board board = new Board("My Board", owner);

            // When
            boardRepository.create(board);

            // Then
            Board retrieved = boardRepository.getById(board.getId());
            assertThat(retrieved.getOwnerId()).isEqualTo(owner.getId());
            assertThat(retrieved.getOwnerUsername()).isEqualTo("boardowner");
            assertThat(retrieved.getOwnerEmail()).isEqualTo("boardowner@test.com");
        }
    }

    @Nested
    @DisplayName("Read Operations")
    class ReadOperationsTest {

        @Test
        @DisplayName("getById should return null for non-existent board")
        void getByIdShouldReturnNullForNonExistentBoard() {
            // Given
            UUID nonExistentId = UUID.randomUUID();

            // When
            Board result = boardRepository.getById(nonExistentId);

            // Then
            assertThat(result).isNull();
        }

        @Test
        @DisplayName("getAll should return empty list when no boards exist")
        void getAllShouldReturnEmptyListWhenNoBoardsExist() {
            // When
            List<Board> result = boardRepository.getAll();

            // Then
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("getAll should return all boards")
        void getAllShouldReturnAllBoards() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board1 = new Board("Board 1", owner);
            Board board2 = new Board("Board 2", owner);
            Board board3 = new Board("Board 3", owner);
            boardRepository.create(board1);
            boardRepository.create(board2);
            boardRepository.create(board3);

            // When
            List<Board> result = boardRepository.getAll();

            // Then
            assertThat(result).hasSize(3);
            assertThat(result).extracting(Board::getName)
                    .containsExactlyInAnyOrder("Board 1", "Board 2", "Board 3");
        }
    }

    @Nested
    @DisplayName("Update Operations")
    class UpdateOperationsTest {

        @Test
        @DisplayName("update should modify board data")
        void updateShouldModifyBoardData() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = new Board("Original Name", owner);
            boardRepository.create(board);

            // When
            board.setName("Updated Name");
            boolean result = boardRepository.update(board);

            // Then
            assertThat(result).isTrue();
            Board retrieved = boardRepository.getById(board.getId());
            assertThat(retrieved.getName()).isEqualTo("Updated Name");
        }

        @Test
        @DisplayName("update should increment version")
        void updateShouldIncrementVersion() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = new Board("Test Board", owner);
            boardRepository.create(board);
            int initialVersion = board.getVersion();

            // When
            board.setName("Updated");
            boardRepository.update(board);

            // Then
            Board retrieved = boardRepository.getById(board.getId());
            assertThat(retrieved.getVersion()).isEqualTo(initialVersion + 1);
        }

        @Test
        @DisplayName("update should return false for non-existent board")
        void updateShouldReturnFalseForNonExistentBoard() {
            // Given
            Board board = new Board();
            board.setId(UUID.randomUUID());
            board.setName("Ghost Board");

            // When
            boolean result = boardRepository.update(board);

            // Then
            assertThat(result).isFalse();
        }
    }

    @Nested
    @DisplayName("Delete Operations")
    class DeleteOperationsTest {

        @Test
        @DisplayName("delete should remove board")
        void deleteShouldRemoveBoard() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = new Board("To Delete", owner);
            boardRepository.create(board);

            // When
            boolean result = boardRepository.delete(board.getId());

            // Then
            assertThat(result).isTrue();
            assertThat(boardRepository.getById(board.getId())).isNull();
        }

        @Test
        @DisplayName("delete should remove all board members")
        void deleteShouldRemoveAllBoardMembers() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Account member1 = createAndSaveAccount("member1", "member1@example.com", false);
            Account member2 = createAndSaveAccount("member2", "member2@example.com", false);
            Board board = new Board("Board with Members", owner);
            boardRepository.create(board);

            BoardMember bm1 = BoardMember.fromAccount(board.getId(), member1, Instant.now());
            BoardMember bm2 = BoardMember.fromAccount(board.getId(), member2, Instant.now());
            boardRepository.addMember(board.getId(), bm1);
            boardRepository.addMember(board.getId(), bm2);

            // When
            boardRepository.delete(board.getId());

            // Then
            List<BoardMember> members = boardRepository.getMembers(board.getId());
            assertThat(members).isEmpty();
        }

        @Test
        @DisplayName("delete should return false for non-existent board")
        void deleteShouldReturnFalseForNonExistentBoard() {
            // Given
            UUID nonExistentId = UUID.randomUUID();

            // When
            boolean result = boardRepository.delete(nonExistentId);

            // Then
            assertThat(result).isFalse();
        }
    }

    @Nested
    @DisplayName("Board Member Operations")
    class BoardMemberOperationsTest {

        @Test
        @DisplayName("addMember should add member to board")
        void addMemberShouldAddMemberToBoard() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Account member = createAndSaveAccount("member", "member@example.com", false);
            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            BoardMember boardMember = BoardMember.fromAccount(board.getId(), member, Instant.now());

            // When
            boardRepository.addMember(board.getId(), boardMember);

            // Then
            List<BoardMember> members = boardRepository.getMembers(board.getId());
            assertThat(members).hasSize(1);
            assertThat(members.get(0).getAccountId()).isEqualTo(member.getId());
            assertThat(members.get(0).getAccountUsername()).isEqualTo("member");
        }

        @Test
        @DisplayName("addMember should denormalize account data")
        void addMemberShouldDenormalizeAccountData() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Account member = createAndSaveAccount("testmember", "testmember@example.com", false);
            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            // Truncate to millis as Cassandra only stores millisecond precision
            Instant joinedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
            BoardMember boardMember = BoardMember.fromAccount(board.getId(), member, joinedAt);

            // When
            boardRepository.addMember(board.getId(), boardMember);

            // Then
            List<BoardMember> members = boardRepository.getMembers(board.getId());
            assertThat(members).hasSize(1);
            BoardMember retrieved = members.get(0);
            assertThat(retrieved.getAccountId()).isEqualTo(member.getId());
            assertThat(retrieved.getAccountUsername()).isEqualTo("testmember");
            assertThat(retrieved.getAccountEmail()).isEqualTo("testmember@example.com");
            assertThat(retrieved.getJoinedAt()).isEqualTo(joinedAt);
        }

        @Test
        @DisplayName("removeMember should remove member from board")
        void removeMemberShouldRemoveMemberFromBoard() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Account member = createAndSaveAccount("member", "member@example.com", false);
            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            BoardMember boardMember = BoardMember.fromAccount(board.getId(), member, Instant.now());
            boardRepository.addMember(board.getId(), boardMember);

            // When
            boardRepository.removeMember(board.getId(), member.getId());

            // Then
            List<BoardMember> members = boardRepository.getMembers(board.getId());
            assertThat(members).isEmpty();
        }

        @Test
        @DisplayName("getMembers should return empty list for board with no members")
        void getMembersShouldReturnEmptyListForBoardWithNoMembers() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = new Board("Empty Board", owner);
            boardRepository.create(board);

            // When
            List<BoardMember> members = boardRepository.getMembers(board.getId());

            // Then
            assertThat(members).isEmpty();
        }

        @Test
        @DisplayName("getMembers should return all board members")
        void getMembersShouldReturnAllBoardMembers() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Account member1 = createAndSaveAccount("member1", "member1@example.com", false);
            Account member2 = createAndSaveAccount("member2", "member2@example.com", false);
            Account member3 = createAndSaveAccount("member3", "member3@example.com", false);
            Board board = new Board("Full Board", owner);
            boardRepository.create(board);

            boardRepository.addMember(board.getId(), BoardMember.fromAccount(board.getId(), member1, Instant.now()));
            boardRepository.addMember(board.getId(), BoardMember.fromAccount(board.getId(), member2, Instant.now()));
            boardRepository.addMember(board.getId(), BoardMember.fromAccount(board.getId(), member3, Instant.now()));

            // When
            List<BoardMember> members = boardRepository.getMembers(board.getId());

            // Then
            assertThat(members).hasSize(3);
            assertThat(members).extracting(BoardMember::getAccountUsername)
                    .containsExactlyInAnyOrder("member1", "member2", "member3");
        }

        @Test
        @DisplayName("isMember should return true for existing member")
        void isMemberShouldReturnTrueForExistingMember() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Account member = createAndSaveAccount("member", "member@example.com", false);
            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            boardRepository.addMember(board.getId(), BoardMember.fromAccount(board.getId(), member, Instant.now()));

            // When
            boolean result = boardRepository.isMember(board.getId(), member.getId());

            // Then
            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("isMember should return false for non-member")
        void isMemberShouldReturnFalseForNonMember() {
            // Given
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Account nonMember = createAndSaveAccount("nonmember", "nonmember@example.com", false);
            Board board = new Board("Test Board", owner);
            boardRepository.create(board);

            // When
            boolean result = boardRepository.isMember(board.getId(), nonMember.getId());

            // Then
            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("isMember should return false for non-existent board")
        void isMemberShouldReturnFalseForNonExistentBoard() {
            // Given
            UUID nonExistentBoardId = UUID.randomUUID();
            UUID accountId = UUID.randomUUID();

            // When
            boolean result = boardRepository.isMember(nonExistentBoardId, accountId);

            // Then
            assertThat(result).isFalse();
        }
    }
}
