import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.Board;
import org.example.Entities.User;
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

    @BeforeEach
    void setUpRepository() {
        boardRepository = new MongoBoardRepository(database);
        accountRepository = new MongoAccountRepository(database);
    }

    @Test
    void testCreateBoard_Success() {
        Board board = new Board("Test Board");
        boardRepository.create(board);

        assertNotNull(board.getId());
        Board retrieved = boardRepository.getById(board.getId());
        assertNotNull(retrieved);
        assertEquals("Test Board", retrieved.getName());
    }

    @Test
    void testGetById_ExistingBoard_ReturnsBoard() {
        Board board = new Board("Test Board");
        boardRepository.create(board);

        Board retrieved = boardRepository.getById(board.getId());
        assertNotNull(retrieved);
        assertEquals(board.getName(), retrieved.getName());
    }

    @Test
    void testGetAll_ReturnsAllBoards() {
        Board board1 = new Board("Board 1");
        Board board2 = new Board("Board 2");
        boardRepository.create(board1);
        boardRepository.create(board2);

        List<Board> boards = boardRepository.getAll();
        assertEquals(2, boards.size());
    }

    @Test
    void testUpdate_Success() {
        Board board = new Board("Original Name");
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
        Board board = new Board("Test Board");
        boardRepository.create(board);

        boolean deleted = boardRepository.delete(board.getId());
        assertTrue(deleted);

        Board retrieved = boardRepository.getById(board.getId());
        assertNull(retrieved);
    }

    @Test
    void testAddMember_Success() {
        Board board = new Board("Test Board");
        boardRepository.create(board);

        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        boolean added = boardRepository.addMember(board.getId(), user.getId());
        assertTrue(added);

        Board retrieved = boardRepository.getById(board.getId());
        assertTrue(retrieved.getMemberIds().contains(user.getId()));
    }

    @Test
    void testRemoveMember_Success() {
        Board board = new Board("Test Board");
        boardRepository.create(board);

        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        boardRepository.addMember(board.getId(), user.getId());
        boolean removed = boardRepository.removeMember(board.getId(), user.getId());
        assertTrue(removed);

        Board retrieved = boardRepository.getById(board.getId());
        assertFalse(retrieved.getMemberIds().contains(user.getId()));
    }

    @Test
    void testGetBoardsByMemberId_ReturnsCorrectBoards() {
        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        Board board1 = new Board("Board 1");
        Board board2 = new Board("Board 2");
        Board board3 = new Board("Board 3");
        boardRepository.create(board1);
        boardRepository.create(board2);
        boardRepository.create(board3);

        boardRepository.addMember(board1.getId(), user.getId());
        boardRepository.addMember(board2.getId(), user.getId());

        List<Board> userBoards = boardRepository.getBoardsByMemberId(user.getId());
        assertEquals(2, userBoards.size());
    }

    @Test
    void testBoardToDocument_CorrectStructure() {
        Board board = new Board("Test Board");
        board.setId(new ObjectId());

        Document doc = BoardMapper.toDocument(board);

        assertEquals("Test Board", doc.getString("name"));
        assertEquals(0, doc.getInteger("version"));
        assertNotNull(doc.getList("memberIds", ObjectId.class));
    }

    @Test
    void testDocumentToBoard_CorrectMapping() {
        ObjectId id = new ObjectId();
        Document doc = new Document()
                .append("_id", id)
                .append("name", "Test Board")
                .append("version", 0)
                .append("memberIds", List.of());

        Board board = BoardMapper.fromDocument(doc);

        assertEquals(id, board.getId());
        assertEquals("Test Board", board.getName());
        assertEquals(0, board.getVersion());
    }
}
