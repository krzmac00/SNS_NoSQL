import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.Board;
import org.example.Entities.User;
import org.example.Mappers.AccountMapper;
import org.example.Mappers.BoardMapper;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MongoBoardRepositoryTest extends BaseMongoRepositoryTest {
    private MongoBoardRepository boardRepository;
    private MongoAccountRepository accountRepository;
    private User defaultOwner;

    @BeforeEach
    void setUpRepository() {
        boardRepository = new MongoBoardRepository(database);
        accountRepository = new MongoAccountRepository(database);

        defaultOwner = new User("owner@example.com", "password123");
        accountRepository.create(defaultOwner);
    }

    @Test
    void testCreateBoard_Success() {
        Board board = new Board("Test Board", defaultOwner);
        boardRepository.create(board);

        assertNotNull(board.getId());
        Board retrieved = boardRepository.getById(board.getId());
        assertNotNull(retrieved);
        assertEquals("Test Board", retrieved.getName());
        assertEquals(defaultOwner.getId(), retrieved.getOwner().getId());
    }

    @Test
    void testGetById_ExistingBoard_ReturnsBoard() {
        Board board = new Board("Test Board", defaultOwner);
        boardRepository.create(board);

        Board retrieved = boardRepository.getById(board.getId());
        assertNotNull(retrieved);
        assertEquals(board.getName(), retrieved.getName());
    }

    @Test
    void testGetAll_ReturnsAllBoards() {
        Board board1 = new Board("Board 1", defaultOwner);
        Board board2 = new Board("Board 2", defaultOwner);
        boardRepository.create(board1);
        boardRepository.create(board2);

        List<Board> boards = boardRepository.getAll();
        assertEquals(2, boards.size());
    }

    @Test
    void testUpdate_Success() {
        Board board = new Board("Original Name", defaultOwner);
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
        Board board = new Board("Test Board", defaultOwner);
        boardRepository.create(board);

        boolean deleted = boardRepository.delete(board.getId());
        assertTrue(deleted);

        Board retrieved = boardRepository.getById(board.getId());
        assertNull(retrieved);
    }

    @Test
    void testAddMember_Success() {
        Board board = new Board("Test Board", defaultOwner);
        boardRepository.create(board);

        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        boolean added = boardRepository.addMember(board.getId(), user);
        assertTrue(added);

        Board retrieved = boardRepository.getById(board.getId());
        assertTrue(retrieved.getMembers().stream().anyMatch(m -> m.getId().equals(user.getId())));
    }

    @Test
    void testRemoveMember_Success() {
        Board board = new Board("Test Board", defaultOwner);
        boardRepository.create(board);

        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        boardRepository.addMember(board.getId(), user);
        boolean removed = boardRepository.removeMember(board.getId(), user.getId());
        assertTrue(removed);

        Board retrieved = boardRepository.getById(board.getId());
        assertFalse(retrieved.getMembers().stream().anyMatch(m -> m.getId().equals(user.getId())));
    }

    @Test
    void testGetBoardsByMember_ReturnsCorrectBoards() {
        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        Board board1 = new Board("Board 1", defaultOwner);
        Board board2 = new Board("Board 2", defaultOwner);
        Board board3 = new Board("Board 3", defaultOwner);
        boardRepository.create(board1);
        boardRepository.create(board2);
        boardRepository.create(board3);

        boardRepository.addMember(board1.getId(), user);
        boardRepository.addMember(board2.getId(), user);

        List<Board> userBoards = boardRepository.getBoardsByMember(user);
        assertEquals(2, userBoards.size());
    }

    @Test
    void testBoardToDocument_CorrectStructure() {
        Board board = new Board("Test Board", defaultOwner);
        board.setId(new ObjectId());

        Document doc = BoardMapper.toDocument(board);

        assertEquals("Test Board", doc.getString("name"));
        assertEquals(0, doc.getInteger("version"));
        assertNotNull(doc.get("owner", Document.class));
        assertNotNull(doc.getList("members", Document.class));
    }

    @Test
    void testDocumentToBoard_CorrectMapping() {
        ObjectId id = new ObjectId();
        Document ownerDoc = AccountMapper.toDocumentShallow(defaultOwner);
        Document doc = new Document()
                .append("_id", id)
                .append("name", "Test Board")
                .append("owner", ownerDoc)
                .append("version", 0)
                .append("members", List.of());

        Board board = BoardMapper.fromDocument(doc);

        assertEquals(id, board.getId());
        assertEquals("Test Board", board.getName());
        assertEquals(defaultOwner.getId(), board.getOwner().getId());
        assertEquals(0, board.getVersion());
    }
}
