package org.example;

import org.example.Entities.*;
import org.example.Repositories.CassandraAccountRepository;
import org.example.Repositories.CassandraBoardRepository;
import org.example.Repositories.CassandraPostRepository;
import org.junit.jupiter.api.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("CassandraPostRepository Integration Tests")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CassandraPostRepositoryTest extends BaseCassandraRepositoryTest {

    private static CassandraPostRepository postRepository;
    private static CassandraBoardRepository boardRepository;
    private static CassandraAccountRepository accountRepository;

    @BeforeAll
    static void setUpRepository() {
        postRepository = new CassandraPostRepository(session);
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

    private Board createAndSaveBoard(String name, Account owner) {
        Board board = new Board(name, owner);
        boardRepository.create(board);
        // Add owner as member
        boardRepository.addMember(board.getId(), BoardMember.fromAccount(board.getId(), owner, Instant.now()));
        return board;
    }

    @Nested
    @DisplayName("Create Operations")
    class CreateOperationsTest {

        @Test
        @DisplayName("create should persist post and allow retrieval by ID")
        void createShouldPersistPostAndAllowRetrievalById() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Test content", creator, board);

            // When
            postRepository.create(post);

            // Then
            Post retrieved = postRepository.getById(post.getId());
            assertThat(retrieved).isNotNull();
            assertThat(retrieved.getContent()).isEqualTo("Test content");
            assertThat(retrieved.getCreatorId()).isEqualTo(creator.getId());
            assertThat(retrieved.getBoardId()).isEqualTo(board.getId());
        }

        @Test
        @DisplayName("create should denormalize creator data")
        void createShouldDenormalizeCreatorData() {
            // Given
            Account creator = createAndSaveAccount("postcreator", "postcreator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Test content", creator, board);

            // When
            postRepository.create(post);

            // Then
            Post retrieved = postRepository.getById(post.getId());
            assertThat(retrieved.getCreatorId()).isEqualTo(creator.getId());
            assertThat(retrieved.getCreatorUsername()).isEqualTo("postcreator");
            assertThat(retrieved.getCreatorEmail()).isEqualTo("postcreator@example.com");
        }

        @Test
        @DisplayName("create should denormalize board data")
        void createShouldDenormalizeBoardData() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("boardowner", "boardowner@example.com", true);
            Board board = createAndSaveBoard("My Test Board", owner);

            Post post = new Post("Test content", creator, board);

            // When
            postRepository.create(post);

            // Then
            Post retrieved = postRepository.getById(post.getId());
            assertThat(retrieved.getBoardId()).isEqualTo(board.getId());
            assertThat(retrieved.getBoardName()).isEqualTo("My Test Board");
            assertThat(retrieved.getBoardOwnerId()).isEqualTo(owner.getId());
            assertThat(retrieved.getBoardOwnerUsername()).isEqualTo("boardowner");
            assertThat(retrieved.getBoardOwnerEmail()).isEqualTo("boardowner@example.com");
        }

        @Test
        @DisplayName("create should allow retrieval by board ID")
        void createShouldAllowRetrievalByBoardId() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Test content", creator, board);
            postRepository.create(post);

            // When
            List<Post> posts = postRepository.getByBoardId(board.getId());

            // Then
            assertThat(posts).hasSize(1);
            assertThat(posts.get(0).getId()).isEqualTo(post.getId());
        }

        @Test
        @DisplayName("create should allow retrieval by creator ID")
        void createShouldAllowRetrievalByCreatorId() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Test content", creator, board);
            postRepository.create(post);

            // When
            List<Post> posts = postRepository.getByCreatorId(creator.getId());

            // Then
            assertThat(posts).hasSize(1);
            assertThat(posts.get(0).getId()).isEqualTo(post.getId());
        }

        @Test
        @DisplayName("create should generate UUID if not set")
        void createShouldGenerateUuidIfNotSet() {
            // Given
            Post post = new Post();
            post.setContent("Test");
            post.setCreatorId(UUID.randomUUID());
            post.setBoardId(UUID.randomUUID());
            post.setCreatedAt(Instant.now());

            // When
            postRepository.create(post);

            // Then
            assertThat(post.getId()).isNotNull();
            Post retrieved = postRepository.getById(post.getId());
            assertThat(retrieved).isNotNull();
        }
    }

    @Nested
    @DisplayName("Read Operations")
    class ReadOperationsTest {

        @Test
        @DisplayName("getById should return null for non-existent post")
        void getByIdShouldReturnNullForNonExistentPost() {
            // Given
            UUID nonExistentId = UUID.randomUUID();

            // When
            Post result = postRepository.getById(nonExistentId);

            // Then
            assertThat(result).isNull();
        }

        @Test
        @DisplayName("getAll should return empty list when no posts exist")
        void getAllShouldReturnEmptyListWhenNoPostsExist() {
            // When
            List<Post> result = postRepository.getAll();

            // Then
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("getAll should return all posts")
        void getAllShouldReturnAllPosts() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post1 = new Post("Content 1", creator, board);
            Post post2 = new Post("Content 2", creator, board);
            Post post3 = new Post("Content 3", creator, board);
            postRepository.create(post1);
            postRepository.create(post2);
            postRepository.create(post3);

            // When
            List<Post> result = postRepository.getAll();

            // Then
            assertThat(result).hasSize(3);
            assertThat(result).extracting(Post::getContent)
                    .containsExactlyInAnyOrder("Content 1", "Content 2", "Content 3");
        }

        @Test
        @DisplayName("getByBoardId should return empty list for board with no posts")
        void getByBoardIdShouldReturnEmptyListForBoardWithNoPosts() {
            // Given
            UUID boardId = UUID.randomUUID();

            // When
            List<Post> result = postRepository.getByBoardId(boardId);

            // Then
            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("getByBoardId should return only posts for specified board")
        void getByBoardIdShouldReturnOnlyPostsForSpecifiedBoard() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board1 = createAndSaveBoard("Board 1", owner);
            Board board2 = createAndSaveBoard("Board 2", owner);

            Post post1 = new Post("Board 1 Post 1", creator, board1);
            Post post2 = new Post("Board 1 Post 2", creator, board1);
            Post post3 = new Post("Board 2 Post", creator, board2);
            postRepository.create(post1);
            postRepository.create(post2);
            postRepository.create(post3);

            // When
            List<Post> result = postRepository.getByBoardId(board1.getId());

            // Then
            assertThat(result).hasSize(2);
            assertThat(result).extracting(Post::getContent)
                    .containsExactlyInAnyOrder("Board 1 Post 1", "Board 1 Post 2");
        }

        @Test
        @DisplayName("getByCreatorId should return only posts by specified creator")
        void getByCreatorIdShouldReturnOnlyPostsBySpecifiedCreator() {
            // Given
            Account creator1 = createAndSaveAccount("creator1", "creator1@example.com", false);
            Account creator2 = createAndSaveAccount("creator2", "creator2@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post1 = new Post("Creator 1 Post 1", creator1, board);
            Post post2 = new Post("Creator 1 Post 2", creator1, board);
            Post post3 = new Post("Creator 2 Post", creator2, board);
            postRepository.create(post1);
            postRepository.create(post2);
            postRepository.create(post3);

            // When
            List<Post> result = postRepository.getByCreatorId(creator1.getId());

            // Then
            assertThat(result).hasSize(2);
            assertThat(result).extracting(Post::getContent)
                    .containsExactlyInAnyOrder("Creator 1 Post 1", "Creator 1 Post 2");
        }
    }

    @Nested
    @DisplayName("Update Operations")
    class UpdateOperationsTest {

        @Test
        @DisplayName("update should modify post content")
        void updateShouldModifyPostContent() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Original content", creator, board);
            postRepository.create(post);

            // When
            post.setContent("Updated content");
            boolean result = postRepository.update(post);

            // Then
            assertThat(result).isTrue();
            Post retrieved = postRepository.getById(post.getId());
            assertThat(retrieved.getContent()).isEqualTo("Updated content");
        }

        @Test
        @DisplayName("update should increment version")
        void updateShouldIncrementVersion() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Content", creator, board);
            postRepository.create(post);
            int initialVersion = post.getVersion();

            // When
            post.setContent("Updated");
            postRepository.update(post);

            // Then
            Post retrieved = postRepository.getById(post.getId());
            assertThat(retrieved.getVersion()).isEqualTo(initialVersion + 1);
        }

        @Test
        @DisplayName("update should return false for non-existent post")
        void updateShouldReturnFalseForNonExistentPost() {
            // Given
            Post post = new Post();
            post.setId(UUID.randomUUID());
            post.setContent("Ghost");

            // When
            boolean result = postRepository.update(post);

            // Then
            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("update should update all denormalized tables")
        void updateShouldUpdateAllDenormalizedTables() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Original", creator, board);
            postRepository.create(post);

            // When
            post.setContent("Updated");
            postRepository.update(post);

            // Then
            // Check main table
            Post byId = postRepository.getById(post.getId());
            assertThat(byId.getContent()).isEqualTo("Updated");

            // Check by board table
            List<Post> byBoard = postRepository.getByBoardId(board.getId());
            assertThat(byBoard).hasSize(1);
            assertThat(byBoard.get(0).getContent()).isEqualTo("Updated");

            // Check by creator table
            List<Post> byCreator = postRepository.getByCreatorId(creator.getId());
            assertThat(byCreator).hasSize(1);
            assertThat(byCreator.get(0).getContent()).isEqualTo("Updated");
        }
    }

    @Nested
    @DisplayName("Delete Operations")
    class DeleteOperationsTest {

        @Test
        @DisplayName("delete should remove post from all tables")
        void deleteShouldRemovePostFromAllTables() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("To Delete", creator, board);
            postRepository.create(post);

            // When
            boolean result = postRepository.delete(post.getId());

            // Then
            assertThat(result).isTrue();
            assertThat(postRepository.getById(post.getId())).isNull();
            assertThat(postRepository.getByBoardId(board.getId())).isEmpty();
            assertThat(postRepository.getByCreatorId(creator.getId())).isEmpty();
        }

        @Test
        @DisplayName("delete should remove comments for the post")
        void deleteShouldRemoveCommentsForThePost() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Post with comments", creator, board);
            postRepository.create(post);

            Comment comment1 = new Comment(post.getId(), "Comment 1", creator);
            Comment comment2 = new Comment(post.getId(), "Comment 2", creator);
            postRepository.addComment(post.getId(), comment1);
            postRepository.addComment(post.getId(), comment2);

            // When
            postRepository.delete(post.getId());

            // Then
            List<Comment> comments = postRepository.getCommentsByPostId(post.getId());
            assertThat(comments).isEmpty();
        }

        @Test
        @DisplayName("delete should return false for non-existent post")
        void deleteShouldReturnFalseForNonExistentPost() {
            // Given
            UUID nonExistentId = UUID.randomUUID();

            // When
            boolean result = postRepository.delete(nonExistentId);

            // Then
            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("deleteByBoardId should remove all posts for board")
        void deleteByBoardIdShouldRemoveAllPostsForBoard() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post1 = new Post("Post 1", creator, board);
            Post post2 = new Post("Post 2", creator, board);
            Post post3 = new Post("Post 3", creator, board);
            postRepository.create(post1);
            postRepository.create(post2);
            postRepository.create(post3);

            // When
            postRepository.deleteByBoardId(board.getId());

            // Then
            assertThat(postRepository.getByBoardId(board.getId())).isEmpty();
            assertThat(postRepository.getById(post1.getId())).isNull();
            assertThat(postRepository.getById(post2.getId())).isNull();
            assertThat(postRepository.getById(post3.getId())).isNull();
        }
    }

    @Nested
    @DisplayName("Comment Operations")
    class CommentOperationsTest {

        @Test
        @DisplayName("addComment should persist comment")
        void addCommentShouldPersistComment() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Post", creator, board);
            postRepository.create(post);

            Comment comment = new Comment(post.getId(), "Test comment", creator);

            // When
            boolean result = postRepository.addComment(post.getId(), comment);

            // Then
            assertThat(result).isTrue();
            List<Comment> comments = postRepository.getCommentsByPostId(post.getId());
            assertThat(comments).hasSize(1);
            assertThat(comments.get(0).getContent()).isEqualTo("Test comment");
        }

        @Test
        @DisplayName("addComment should denormalize creator data")
        void addCommentShouldDenormalizeCreatorData() {
            // Given
            Account creator = createAndSaveAccount("commenter", "commenter@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Post", owner, board);
            postRepository.create(post);

            Comment comment = new Comment(post.getId(), "Test comment", creator);

            // When
            postRepository.addComment(post.getId(), comment);

            // Then
            List<Comment> comments = postRepository.getCommentsByPostId(post.getId());
            assertThat(comments).hasSize(1);
            Comment retrieved = comments.get(0);
            assertThat(retrieved.getCreatorId()).isEqualTo(creator.getId());
            assertThat(retrieved.getCreatorUsername()).isEqualTo("commenter");
            assertThat(retrieved.getCreatorEmail()).isEqualTo("commenter@example.com");
        }

        @Test
        @DisplayName("deleteComment should remove comment")
        void deleteCommentShouldRemoveComment() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Post", creator, board);
            postRepository.create(post);

            Comment comment = new Comment(post.getId(), "To delete", creator);
            postRepository.addComment(post.getId(), comment);

            // When
            boolean result = postRepository.deleteComment(post.getId(), comment.getId());

            // Then
            assertThat(result).isTrue();
            List<Comment> comments = postRepository.getCommentsByPostId(post.getId());
            assertThat(comments).isEmpty();
        }

        @Test
        @DisplayName("deleteComment should return false for non-existent comment")
        void deleteCommentShouldReturnFalseForNonExistentComment() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Post", creator, board);
            postRepository.create(post);

            // When
            boolean result = postRepository.deleteComment(post.getId(), UUID.randomUUID());

            // Then
            assertThat(result).isFalse();
        }

        @Test
        @DisplayName("updateComment should modify comment content")
        void updateCommentShouldModifyCommentContent() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Post", creator, board);
            postRepository.create(post);

            Comment comment = new Comment(post.getId(), "Original", creator);
            postRepository.addComment(post.getId(), comment);

            // When
            boolean result = postRepository.updateComment(post.getId(), comment.getId(), "Updated");

            // Then
            assertThat(result).isTrue();
            List<Comment> comments = postRepository.getCommentsByPostId(post.getId());
            assertThat(comments).hasSize(1);
            assertThat(comments.get(0).getContent()).isEqualTo("Updated");
        }

        @Test
        @DisplayName("updateComment should increment version")
        void updateCommentShouldIncrementVersion() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Post", creator, board);
            postRepository.create(post);

            Comment comment = new Comment(post.getId(), "Original", creator);
            postRepository.addComment(post.getId(), comment);
            int initialVersion = comment.getVersion();

            // When
            postRepository.updateComment(post.getId(), comment.getId(), "Updated");

            // Then
            List<Comment> comments = postRepository.getCommentsByPostId(post.getId());
            assertThat(comments.get(0).getVersion()).isEqualTo(initialVersion + 1);
        }

        @Test
        @DisplayName("getCommentsByPostId should return empty list for post with no comments")
        void getCommentsByPostIdShouldReturnEmptyListForPostWithNoComments() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Post", creator, board);
            postRepository.create(post);

            // When
            List<Comment> comments = postRepository.getCommentsByPostId(post.getId());

            // Then
            assertThat(comments).isEmpty();
        }

        @Test
        @DisplayName("getCommentsByPostId should return all comments for post")
        void getCommentsByPostIdShouldReturnAllCommentsForPost() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Post", creator, board);
            postRepository.create(post);

            Comment comment1 = new Comment(post.getId(), "Comment 1", creator);
            Comment comment2 = new Comment(post.getId(), "Comment 2", creator);
            Comment comment3 = new Comment(post.getId(), "Comment 3", creator);
            postRepository.addComment(post.getId(), comment1);
            postRepository.addComment(post.getId(), comment2);
            postRepository.addComment(post.getId(), comment3);

            // When
            List<Comment> comments = postRepository.getCommentsByPostId(post.getId());

            // Then
            assertThat(comments).hasSize(3);
            assertThat(comments).extracting(Comment::getContent)
                    .containsExactlyInAnyOrder("Comment 1", "Comment 2", "Comment 3");
        }
    }

    @Nested
    @DisplayName("Denormalization Consistency")
    class DenormalizationConsistencyTest {

        @Test
        @DisplayName("post should be consistent across all tables")
        void postShouldBeConsistentAcrossAllTables() {
            // Given
            Account creator = createAndSaveAccount("creator", "creator@example.com", false);
            Account owner = createAndSaveAccount("owner", "owner@example.com", true);
            Board board = createAndSaveBoard("Test Board", owner);

            Post post = new Post("Test content", creator, board);
            postRepository.create(post);

            // When
            Post byId = postRepository.getById(post.getId());
            List<Post> byBoard = postRepository.getByBoardId(board.getId());
            List<Post> byCreator = postRepository.getByCreatorId(creator.getId());

            // Then
            assertThat(byId.getId()).isEqualTo(byBoard.get(0).getId());
            assertThat(byId.getId()).isEqualTo(byCreator.get(0).getId());
            assertThat(byId.getContent()).isEqualTo(byBoard.get(0).getContent());
            assertThat(byId.getContent()).isEqualTo(byCreator.get(0).getContent());
        }
    }
}
