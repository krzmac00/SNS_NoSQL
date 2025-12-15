import org.example.Entities.*;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.example.Repositories.MongoPostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DataConsistencyTest extends BaseMongoRepositoryTest {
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
    void testBoardMembership_BidirectionalConsistency() {
        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        Board board = new Board("Test Board", user);
        boardRepository.create(board);

        // Add member to board
        boardRepository.addMember(board.getId(), user);
        accountRepository.addBoardToAccount(user.getId(), board);

        // Verify consistency
        Board retrievedBoard = boardRepository.getById(board.getId());
        Account retrievedAccount = accountRepository.getById(user.getId());

        assertTrue(retrievedBoard.getMembers().stream().anyMatch(m -> m.getId().equals(user.getId())));
        assertTrue(retrievedAccount.getBoards().stream().anyMatch(b -> b.getId().equals(board.getId())));
    }

    @Test
    void testPostDeletion_CommentsRemovedAutomatically() {
        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        Board board = new Board("Test Board", user);
        boardRepository.create(board);

        Post post = new Post("Test content", user, board);
        postRepository.create(post);

        // Add comments
        Comment comment1 = new Comment("Comment 1", user);
        Comment comment2 = new Comment("Comment 2", user);
        postRepository.addComment(post.getId(), comment1);
        postRepository.addComment(post.getId(), comment2);

        // Verify comments exist
        Post retrievedPost = postRepository.getById(post.getId());
        assertEquals(2, retrievedPost.getComments().size());

        // Delete post
        postRepository.delete(post.getId());

        // Verify post and comments are gone
        Post deletedPost = postRepository.getById(post.getId());
        assertNull(deletedPost);
    }

    @Test
    void testAccountDeletion_CleanupPosts() {
        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        Board board = new Board("Test Board", user);
        boardRepository.create(board);

        Post post1 = new Post("Content 1", user, board);
        Post post2 = new Post("Content 2", user, board);
        postRepository.create(post1);
        postRepository.create(post2);

        // Delete posts by creator
        postRepository.deleteByCreator(user);

        // Delete account
        accountRepository.delete(user.getId());

        // Verify cleanup
        List<Post> userPosts = postRepository.getByCreator(user);
        assertTrue(userPosts.isEmpty());

        Account deletedAccount = accountRepository.getById(user.getId());
        assertNull(deletedAccount);
    }

    @Test
    void testConcurrentUpdates_OptimisticLocking() {
        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        // Simulate concurrent updates
        Account account1 = accountRepository.getById(user.getId());
        Account account2 = accountRepository.getById(user.getId());

        account1.setPassword("newpassword1");
        boolean firstUpdate = accountRepository.update(account1);
        assertTrue(firstUpdate);

        // Second update should fail due to version conflict
        account2.setPassword("newpassword2");
        boolean secondUpdate = accountRepository.update(account2);
        assertFalse(secondUpdate);

        // Verify final state
        Account finalAccount = accountRepository.getById(user.getId());
        assertEquals("newpassword1", finalAccount.getPassword());
        assertEquals(1, finalAccount.getVersion());
    }

    @Test
    void testBoardDeletion_CleanupPosts() {
        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        Board board = new Board("Test Board", user);
        boardRepository.create(board);
        boardRepository.addMember(board.getId(), user);

        Post post1 = new Post("Content 1", user, board);
        Post post2 = new Post("Content 2", user, board);
        postRepository.create(post1);
        postRepository.create(post2);

        // Delete all posts in board
        postRepository.deleteByBoard(board);

        // Delete board
        boardRepository.delete(board.getId());

        // Verify cleanup
        List<Post> boardPosts = postRepository.getByBoard(board);
        assertTrue(boardPosts.isEmpty());

        Board deletedBoard = boardRepository.getById(board.getId());
        assertNull(deletedBoard);
    }

    @Test
    void testMultipleBoardMemberships() {
        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        Board board1 = new Board("Board 1", user);
        Board board2 = new Board("Board 2", user);
        Board board3 = new Board("Board 3", user);
        boardRepository.create(board1);
        boardRepository.create(board2);
        boardRepository.create(board3);

        // Add user to multiple boards
        boardRepository.addMember(board1.getId(), user);
        boardRepository.addMember(board2.getId(), user);
        boardRepository.addMember(board3.getId(), user);

        accountRepository.addBoardToAccount(user.getId(), board1);
        accountRepository.addBoardToAccount(user.getId(), board2);
        accountRepository.addBoardToAccount(user.getId(), board3);

        // Verify user's board memberships
        Account retrievedUser = accountRepository.getById(user.getId());
        assertEquals(3, retrievedUser.getBoards().size());

        // Verify boards have the user
        List<Board> userBoards = boardRepository.getBoardsByMember(user);
        assertEquals(3, userBoards.size());
    }

    @Test
    void testCommentOwnership_Verification() {
        User user1 = new User("user1@example.com", "password123");
        User user2 = new User("user2@example.com", "password123");
        accountRepository.create(user1);
        accountRepository.create(user2);

        Board board = new Board("Test Board", user1);
        boardRepository.create(board);

        Post post = new Post("Test content", user1, board);
        postRepository.create(post);

        Comment comment = new Comment("User 1's comment", user1);
        postRepository.addComment(post.getId(), comment);

        // Verify comment ownership
        Post retrievedPost = postRepository.getById(post.getId());
        Comment retrievedComment = retrievedPost.getComments().get(0);
        assertEquals(user1.getId(), retrievedComment.getCreator().getId());
    }

    @Test
    void testPostBoardRelationship() {
        User user = new User("test@example.com", "password123");
        accountRepository.create(user);

        Board board = new Board("Test Board", user);
        boardRepository.create(board);
        boardRepository.addMember(board.getId(), user);

        Post post = new Post("Test content", user, board);
        postRepository.create(post);

        // Verify relationship
        Post retrievedPost = postRepository.getById(post.getId());
        assertEquals(board.getId(), retrievedPost.getBoard().getId());
        assertEquals(user.getId(), retrievedPost.getCreator().getId());

        // Verify board's posts
        List<Post> boardPosts = postRepository.getByBoard(board);
        assertEquals(1, boardPosts.size());
        assertEquals(post.getId(), boardPosts.get(0).getId());
    }
}
