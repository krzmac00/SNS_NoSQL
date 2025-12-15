import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.*;
import org.example.Mappers.AccountSnapshotMapper;
import org.example.Mappers.BoardMapper;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MongoBoardRepositoryTest extends BaseMongoRepositoryTest {
    private MongoBoardRepository boardRepository;
    private MongoAccountRepository accountRepository;
    private User defaultOwner;
    private AccountSnapshot defaultOwnerSnapshot;

    @BeforeEach
    void setUpRepository() {
        boardRepository = new MongoBoardRepository(database);
        accountRepository = new MongoAccountRepository(database);

        defaultOwner = new User("owner", "owner@example.com", "password123");
        accountRepository.create(defaultOwner);
        defaultOwnerSnapshot = AccountSnapshot.fromAccount(defaultOwner);
    }

    @Test
    void testCreateBoard_Success() {
        Board board = new Board("Test Board", defaultOwnerSnapshot);
        boardRepository.create(board);

        assertNotNull(board.getId());
        Board retrieved = boardRepository.getById(board.getId());
        assertNotNull(retrieved);
        assertEquals("Test Board", retrieved.getName());
        assertEquals(defaultOwner.getId(), retrieved.getOwner().getId());
    }

    @Test
    void testGetById_ExistingBoard_ReturnsBoard() {
        Board board = new Board("Test Board", defaultOwnerSnapshot);
        boardRepository.create(board);

        Board retrieved = boardRepository.getById(board.getId());
        assertNotNull(retrieved);
        assertEquals(board.getName(), retrieved.getName());
    }

    @Test
    void testGetAll_ReturnsAllBoards() {
        Board board1 = new Board("Board 1", defaultOwnerSnapshot);
        Board board2 = new Board("Board 2", defaultOwnerSnapshot);
        boardRepository.create(board1);
        boardRepository.create(board2);

        List<Board> boards = boardRepository.getAll();
        assertEquals(2, boards.size());
    }

    @Test
    void testUpdate_Success() {
        Board board = new Board("Original Name", defaultOwnerSnapshot);
        boardRepository.create(board);

        board.setName("Updated Name");
        boolean updated = boardRepository.update(board);

        assertTrue(updated);
        Board retrieved = boardRepository.getById(board.getId());
        assertEquals("Updated Name", retrieved.getName());
        assertEquals(1, retrieved.getVersion());
    }

    @Test
    void testDelete_Success() {
        Board board = new Board("Test Board", defaultOwnerSnapshot);
        boardRepository.create(board);

        boolean deleted = boardRepository.delete(board.getId());
        assertTrue(deleted);

        Board retrieved = boardRepository.getById(board.getId());
        assertNull(retrieved);
    }

    @Test
    void testAddMember_Success() {
        Board board = new Board("Test Board", defaultOwnerSnapshot);
        boardRepository.create(board);

        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        BoardMember member = BoardMember.fromAccount(user, Instant.now());
        boolean added = boardRepository.addMember(board.getId(), member);
        assertTrue(added);

        Board retrieved = boardRepository.getById(board.getId());
        assertTrue(retrieved.getMembers().stream().anyMatch(m -> m.getAccount().getId().equals(user.getId())));
    }

    @Test
    void testRemoveMember_Success() {
        Board board = new Board("Test Board", defaultOwnerSnapshot);
        boardRepository.create(board);

        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        BoardMember member = BoardMember.fromAccount(user, Instant.now());
        boardRepository.addMember(board.getId(), member);
        boolean removed = boardRepository.removeMember(board.getId(), user.getId());
        assertTrue(removed);

        Board retrieved = boardRepository.getById(board.getId());
        assertFalse(retrieved.getMembers().stream().anyMatch(m -> m.getAccount().getId().equals(user.getId())));
    }

    @Test
    void testGetBoardsByMember_ReturnsCorrectBoards() {
        User user = new User("testuser", "test@example.com", "password123");
        accountRepository.create(user);

        Board board1 = new Board("Board 1", defaultOwnerSnapshot);
        Board board2 = new Board("Board 2", defaultOwnerSnapshot);
        Board board3 = new Board("Board 3", defaultOwnerSnapshot);
        boardRepository.create(board1);
        boardRepository.create(board2);
        boardRepository.create(board3);

        BoardMember member = BoardMember.fromAccount(user, Instant.now());
        boardRepository.addMember(board1.getId(), member);
        boardRepository.addMember(board2.getId(), member);

        List<Board> userBoards = boardRepository.getBoardsByMember(user.getId());
        assertEquals(2, userBoards.size());
    }

    @Test
    void testGetBoardsByOwner_ReturnsCorrectBoards() {
        Board board1 = new Board("Board 1", defaultOwnerSnapshot);
        Board board2 = new Board("Board 2", defaultOwnerSnapshot);
        boardRepository.create(board1);
        boardRepository.create(board2);

        User otherOwner = new User("other", "other@example.com", "password123");
        accountRepository.create(otherOwner);
        AccountSnapshot otherOwnerSnapshot = AccountSnapshot.fromAccount(otherOwner);
        Board board3 = new Board("Board 3", otherOwnerSnapshot);
        boardRepository.create(board3);

        List<Board> ownerBoards = boardRepository.getBoardsByOwner(defaultOwner.getId());
        assertEquals(2, ownerBoards.size());
    }

    @Test
    void testBoardToDocument_CorrectStructure() {
        Board board = new Board("Test Board", defaultOwnerSnapshot);
        board.setId(new ObjectId());

        Document doc = BoardMapper.toDocument(board);

        assertEquals("Test Board", doc.getString("name"));
        assertEquals(0, doc.getInteger("version"));
        assertNotNull(doc.get("owner", Document.class));
        assertNotNull(doc.getList("members", Document.class));
        assertNotNull(doc.getList("posts", Document.class));
    }

    @Test
    void testDocumentToBoard_CorrectMapping() {
        ObjectId id = new ObjectId();
        Document ownerDoc = AccountSnapshotMapper.toDocument(defaultOwnerSnapshot);
        Document doc = new Document()
                .append("_id", id)
                .append("name", "Test Board")
                .append("owner", ownerDoc)
                .append("version", 0)
                .append("members", List.of())
                .append("posts", List.of());

        Board board = BoardMapper.fromDocument(doc);

        assertEquals(id, board.getId());
        assertEquals("Test Board", board.getName());
        assertEquals(defaultOwner.getId(), board.getOwner().getId());
        assertEquals(0, board.getVersion());
    }

    @Test
    void testAddPost_Success() {
        Board board = new Board("Test Board", defaultOwnerSnapshot);
        boardRepository.create(board);

        BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(board);
        AccountSnapshot creatorSnapshot = AccountSnapshot.fromAccount(defaultOwner);
        Post post = new Post("Test content", creatorSnapshot, boardSnapshot);
        post.setId(new ObjectId());

        boolean added = boardRepository.addPost(board.getId(), post);
        assertTrue(added);

        Board retrieved = boardRepository.getById(board.getId());
        assertEquals(1, retrieved.getPosts().size());
        assertEquals("Test content", retrieved.getPosts().get(0).getContent());
    }

    @Test
    void testRemovePost_Success() {
        Board board = new Board("Test Board", defaultOwnerSnapshot);
        boardRepository.create(board);

        BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(board);
        AccountSnapshot creatorSnapshot = AccountSnapshot.fromAccount(defaultOwner);
        Post post = new Post("Test content", creatorSnapshot, boardSnapshot);
        post.setId(new ObjectId());

        boardRepository.addPost(board.getId(), post);
        boolean removed = boardRepository.removePost(board.getId(), post.getId());
        assertTrue(removed);

        Board retrieved = boardRepository.getById(board.getId());
        assertEquals(0, retrieved.getPosts().size());
    }
}
