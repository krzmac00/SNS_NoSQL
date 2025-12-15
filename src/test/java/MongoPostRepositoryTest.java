import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.*;
import org.example.Mappers.CommentMapper;
import org.example.Mappers.PostMapper;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.example.Repositories.MongoPostRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MongoPostRepositoryTest extends BaseMongoRepositoryTest {
    private MongoPostRepository postRepository;
    private MongoAccountRepository accountRepository;
    private MongoBoardRepository boardRepository;
    private User testUser;
    private AccountSnapshot testUserSnapshot;
    private Board testBoard;
    private BoardSnapshot testBoardSnapshot;

    @BeforeEach
    void setUpRepository() {
        postRepository = new MongoPostRepository(database);
        accountRepository = new MongoAccountRepository(database);
        boardRepository = new MongoBoardRepository(database);

        // Create test user and board
        testUser = new User("testuser", "test@example.com", "password123");
        accountRepository.create(testUser);
        testUserSnapshot = AccountSnapshot.fromAccount(testUser);

        testBoard = new Board("Test Board", testUserSnapshot);
        boardRepository.create(testBoard);
        testBoardSnapshot = BoardSnapshot.fromBoard(testBoard);

        BoardMember member = BoardMember.fromAccount(testUser, Instant.now());
        boardRepository.addMember(testBoard.getId(), member);
    }

    @Test
    void testCreatePost_Success() {
        Post post = new Post("Test content", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post);

        assertNotNull(post.getId());
        Post retrieved = postRepository.getById(post.getId());
        assertNotNull(retrieved);
        assertEquals("Test content", retrieved.getContent());
    }

    @Test
    void testGetById_ExistingPost_ReturnsPost() {
        Post post = new Post("Test content", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post);

        Post retrieved = postRepository.getById(post.getId());
        assertNotNull(retrieved);
        assertEquals(post.getContent(), retrieved.getContent());
    }

    @Test
    void testGetByBoard_ReturnsPostsForBoard() {
        Post post1 = new Post("Content 1", testUserSnapshot, testBoardSnapshot);
        Post post2 = new Post("Content 2", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post1);
        postRepository.create(post2);

        Board otherBoard = new Board("Other Board", testUserSnapshot);
        boardRepository.create(otherBoard);
        BoardSnapshot otherBoardSnapshot = BoardSnapshot.fromBoard(otherBoard);
        Post otherPost = new Post("Other content", testUserSnapshot, otherBoardSnapshot);
        postRepository.create(otherPost);

        List<Post> boardPosts = postRepository.getByBoard(testBoard);
        assertEquals(2, boardPosts.size());
    }

    @Test
    void testGetByCreator_ReturnsPostsByCreator() {
        Post post1 = new Post("Content 1", testUserSnapshot, testBoardSnapshot);
        Post post2 = new Post("Content 2", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post1);
        postRepository.create(post2);

        User otherUser = new User("otheruser", "other@example.com", "password123");
        accountRepository.create(otherUser);
        AccountSnapshot otherUserSnapshot = AccountSnapshot.fromAccount(otherUser);
        Post otherPost = new Post("Other content", otherUserSnapshot, testBoardSnapshot);
        postRepository.create(otherPost);

        List<Post> userPosts = postRepository.getByCreator(testUser);
        assertEquals(2, userPosts.size());
    }

    @Test
    void testGetAll_ReturnsAllPosts() {
        Post post1 = new Post("Content 1", testUserSnapshot, testBoardSnapshot);
        Post post2 = new Post("Content 2", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post1);
        postRepository.create(post2);

        List<Post> posts = postRepository.getAll();
        assertEquals(2, posts.size());
    }

    @Test
    void testUpdate_Success() {
        Post post = new Post("Original content", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post);

        post.setContent("Updated content");
        boolean updated = postRepository.update(post);

        assertTrue(updated);
        Post retrieved = postRepository.getById(post.getId());
        assertEquals("Updated content", retrieved.getContent());
        assertEquals(1, retrieved.getVersion());
    }

    @Test
    void testDelete_Success() {
        Post post = new Post("Test content", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post);

        boolean deleted = postRepository.delete(post.getId());
        assertTrue(deleted);

        Post retrieved = postRepository.getById(post.getId());
        assertNull(retrieved);
    }

    @Test
    void testAddComment_Success() {
        Post post = new Post("Test content", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post);

        Comment comment = new Comment("Test comment", testUserSnapshot);
        boolean added = postRepository.addComment(post.getId(), comment);

        assertTrue(added);
        Post retrieved = postRepository.getById(post.getId());
        assertEquals(1, retrieved.getComments().size());
        assertEquals("Test comment", retrieved.getComments().get(0).getContent());
    }

    @Test
    void testUpdateComment_Success() {
        Post post = new Post("Test content", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post);

        Comment comment = new Comment("Original comment", testUserSnapshot);
        postRepository.addComment(post.getId(), comment);

        boolean updated = postRepository.updateComment(post.getId(), comment.getId(), "Updated comment");
        assertTrue(updated);

        Post retrieved = postRepository.getById(post.getId());
        assertEquals("Updated comment", retrieved.getComments().get(0).getContent());
    }

    @Test
    void testDeleteComment_Success() {
        Post post = new Post("Test content", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post);

        Comment comment = new Comment("Test comment", testUserSnapshot);
        postRepository.addComment(post.getId(), comment);

        boolean deleted = postRepository.deleteComment(post.getId(), comment.getId());
        assertTrue(deleted);

        Post retrieved = postRepository.getById(post.getId());
        assertEquals(0, retrieved.getComments().size());
    }

    @Test
    void testGetPostWithComments_ReturnsEmbeddedComments() {
        Post post = new Post("Test content", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post);

        Comment comment1 = new Comment("Comment 1", testUserSnapshot);
        Comment comment2 = new Comment("Comment 2", testUserSnapshot);
        postRepository.addComment(post.getId(), comment1);
        postRepository.addComment(post.getId(), comment2);

        Post retrieved = postRepository.getById(post.getId());
        assertEquals(2, retrieved.getComments().size());
    }

    @Test
    void testPostToDocument_CorrectStructure() {
        Post post = new Post("Test content", testUserSnapshot, testBoardSnapshot);
        post.setId(new ObjectId());

        Document doc = PostMapper.toDocument(post);

        assertEquals("Test content", doc.getString("content"));
        assertNotNull(doc.get("creator", Document.class));
        assertNotNull(doc.get("board", Document.class));
        assertEquals(0, doc.getInteger("version"));
        assertNotNull(doc.getList("comments", Document.class));
        assertNotNull(doc.getList("reactions", Document.class));
    }

    @Test
    void testDocumentToPost_CorrectMapping() {
        ObjectId postId = new ObjectId();
        Document creatorDoc = new Document()
                .append("_id", testUser.getId())
                .append("username", testUser.getUsername())
                .append("email", testUser.getEmail());
        Document ownerDoc = new Document()
                .append("_id", testUser.getId())
                .append("username", testUser.getUsername())
                .append("email", testUser.getEmail());
        Document boardDoc = new Document()
                .append("_id", testBoard.getId())
                .append("name", testBoard.getName())
                .append("owner", ownerDoc);
        Document doc = new Document()
                .append("_id", postId)
                .append("content", "Test content")
                .append("creator", creatorDoc)
                .append("board", boardDoc)
                .append("version", 0)
                .append("comments", List.of())
                .append("reactions", List.of());

        Post post = PostMapper.fromDocument(doc);

        assertEquals(postId, post.getId());
        assertEquals("Test content", post.getContent());
        assertEquals(testUser.getId(), post.getCreator().getId());
        assertEquals(testBoard.getId(), post.getBoard().getId());
    }

    @Test
    void testCommentToDocument_CorrectStructure() {
        Comment comment = new Comment("Test comment", testUserSnapshot);

        Document doc = CommentMapper.toDocument(comment);

        assertNotNull(doc.getObjectId("_id"));
        assertEquals("Test comment", doc.getString("content"));
        assertNotNull(doc.get("creator", Document.class));
        assertEquals(0, doc.getInteger("version"));
        assertNotNull(doc.getList("reactions", Document.class));
    }

    @Test
    void testDocumentToComment_CorrectMapping() {
        ObjectId commentId = new ObjectId();
        Document creatorDoc = new Document()
                .append("_id", testUser.getId())
                .append("username", testUser.getUsername())
                .append("email", testUser.getEmail());
        Document doc = new Document()
                .append("_id", commentId)
                .append("content", "Test comment")
                .append("creator", creatorDoc)
                .append("version", 0)
                .append("reactions", List.of());

        Comment comment = CommentMapper.fromDocument(doc);

        assertEquals(commentId, comment.getId());
        assertEquals("Test comment", comment.getContent());
        assertEquals(testUser.getId(), comment.getCreator().getId());
    }

    @Test
    void testPostWithReactions_Success() {
        Post post = new Post("Test content", testUserSnapshot, testBoardSnapshot);
        postRepository.create(post);

        Reaction reaction = Reaction.create(testUser, ReactionType.LIKE);
        post.addReaction(reaction);

        // Re-save to test reactions
        Post postWithReaction = new Post("Test content", testUserSnapshot, testBoardSnapshot);
        postWithReaction.addReaction(reaction);
        postRepository.create(postWithReaction);

        Post retrieved = postRepository.getById(postWithReaction.getId());
        assertEquals(1, retrieved.getReactions().size());
        assertEquals(ReactionType.LIKE, retrieved.getReactions().get(0).getReactionType());
    }
}
