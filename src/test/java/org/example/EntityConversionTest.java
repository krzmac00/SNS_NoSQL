package org.example;

import org.example.Entities.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Entity Conversion Tests")
class EntityConversionTest {

    @Nested
    @DisplayName("AccountByEmail Conversion Tests")
    class AccountByEmailConversionTest {

        @Test
        @DisplayName("fromAccount should copy all fields correctly")
        void fromAccountShouldCopyAllFields() {
            // Given
            Account account = createTestAccount();

            // When
            AccountByEmail result = AccountByEmail.fromAccount(account);

            // Then
            assertThat(result.getId()).isEqualTo(account.getId());
            assertThat(result.getEmail()).isEqualTo(account.getEmail());
            assertThat(result.getUsername()).isEqualTo(account.getUsername());
            assertThat(result.getPassword()).isEqualTo(account.getPassword());
            assertThat(result.getAccountType()).isEqualTo(account.getAccountType());
            assertThat(result.getCreatedAt()).isEqualTo(account.getCreatedAt());
            assertThat(result.getVersion()).isEqualTo(account.getVersion());
            assertThat(result.getBoardIds()).containsExactlyInAnyOrderElementsOf(account.getBoardIds());
            assertThat(result.getPostIds()).containsExactlyInAnyOrderElementsOf(account.getPostIds());
            assertThat(result.getCommentIds()).containsExactlyInAnyOrderElementsOf(account.getCommentIds());
        }

        @Test
        @DisplayName("toAccount should convert back correctly")
        void toAccountShouldConvertBackCorrectly() {
            // Given
            Account original = createTestAccount();
            AccountByEmail accountByEmail = AccountByEmail.fromAccount(original);

            // When
            Account result = accountByEmail.toAccount();

            // Then
            assertThat(result.getId()).isEqualTo(original.getId());
            assertThat(result.getEmail()).isEqualTo(original.getEmail());
            assertThat(result.getUsername()).isEqualTo(original.getUsername());
            assertThat(result.getPassword()).isEqualTo(original.getPassword());
            assertThat(result.getAccountType()).isEqualTo(original.getAccountType());
            assertThat(result.getCreatedAt()).isEqualTo(original.getCreatedAt());
            assertThat(result.getVersion()).isEqualTo(original.getVersion());
        }

        @Test
        @DisplayName("fromAccount should handle null collections")
        void fromAccountShouldHandleNullCollections() {
            // Given
            Account account = new Account();
            account.setId(UUID.randomUUID());
            account.setEmail("test@test.com");
            account.setBoardIds(null);
            account.setPostIds(null);
            account.setCommentIds(null);

            // When
            AccountByEmail result = AccountByEmail.fromAccount(account);

            // Then
            assertThat(result.getBoardIds()).isNotNull().isEmpty();
            assertThat(result.getPostIds()).isNotNull().isEmpty();
            assertThat(result.getCommentIds()).isNotNull().isEmpty();
        }

        @Test
        @DisplayName("Round-trip conversion should preserve data")
        void roundTripConversionShouldPreserveData() {
            // Given
            Account original = createTestAccount();

            // When
            AccountByEmail intermediate = AccountByEmail.fromAccount(original);
            Account result = intermediate.toAccount();

            // Then
            assertThat(result.getId()).isEqualTo(original.getId());
            assertThat(result.getEmail()).isEqualTo(original.getEmail());
            assertThat(result.getUsername()).isEqualTo(original.getUsername());
            assertThat(result.getAccountType()).isEqualTo(original.getAccountType());
            assertThat(result.getBoardIds()).containsExactlyInAnyOrderElementsOf(original.getBoardIds());
        }

        private Account createTestAccount() {
            Account account = new Account("testuser", "test@example.com", "password123", false);
            account.setVersion(5);
            account.addBoardId(UUID.randomUUID());
            account.addBoardId(UUID.randomUUID());
            account.addPostId(UUID.randomUUID());
            account.addCommentId(UUID.randomUUID());
            return account;
        }
    }

    @Nested
    @DisplayName("PostByBoard Conversion Tests")
    class PostByBoardConversionTest {

        @Test
        @DisplayName("fromPost should copy all fields correctly")
        void fromPostShouldCopyAllFields() {
            // Given
            Post post = createTestPost();

            // When
            PostByBoard result = PostByBoard.fromPost(post);

            // Then
            assertThat(result.getId()).isEqualTo(post.getId());
            assertThat(result.getBoardId()).isEqualTo(post.getBoardId());
            assertThat(result.getCreatedAt()).isEqualTo(post.getCreatedAt());
            assertThat(result.getContent()).isEqualTo(post.getContent());
            assertThat(result.getCreatorId()).isEqualTo(post.getCreatorId());
            assertThat(result.getCreatorUsername()).isEqualTo(post.getCreatorUsername());
            assertThat(result.getCreatorEmail()).isEqualTo(post.getCreatorEmail());
            assertThat(result.getBoardName()).isEqualTo(post.getBoardName());
            assertThat(result.getBoardOwnerId()).isEqualTo(post.getBoardOwnerId());
            assertThat(result.getBoardOwnerUsername()).isEqualTo(post.getBoardOwnerUsername());
            assertThat(result.getBoardOwnerEmail()).isEqualTo(post.getBoardOwnerEmail());
            assertThat(result.getVersion()).isEqualTo(post.getVersion());
        }

        @Test
        @DisplayName("toPost should convert back correctly")
        void toPostShouldConvertBackCorrectly() {
            // Given
            Post original = createTestPost();
            PostByBoard postByBoard = PostByBoard.fromPost(original);

            // When
            Post result = postByBoard.toPost();

            // Then
            assertThat(result.getId()).isEqualTo(original.getId());
            assertThat(result.getBoardId()).isEqualTo(original.getBoardId());
            assertThat(result.getCreatedAt()).isEqualTo(original.getCreatedAt());
            assertThat(result.getContent()).isEqualTo(original.getContent());
            assertThat(result.getCreatorId()).isEqualTo(original.getCreatorId());
            assertThat(result.getCreatorUsername()).isEqualTo(original.getCreatorUsername());
            assertThat(result.getCreatorEmail()).isEqualTo(original.getCreatorEmail());
            assertThat(result.getBoardName()).isEqualTo(original.getBoardName());
        }

        @Test
        @DisplayName("Round-trip conversion should preserve all data")
        void roundTripConversionShouldPreserveData() {
            // Given
            Post original = createTestPost();

            // When
            PostByBoard intermediate = PostByBoard.fromPost(original);
            Post result = intermediate.toPost();

            // Then
            assertPostsEqual(original, result);
        }

        private Post createTestPost() {
            Account creator = new Account("creator", "creator@test.com", "pass", false);
            Account owner = new Account("owner", "owner@test.com", "pass", true);
            Board board = new Board("Test Board", owner);

            Post post = new Post("Test content", creator, board);
            post.setVersion(3);
            return post;
        }

        private void assertPostsEqual(Post expected, Post actual) {
            assertThat(actual.getId()).isEqualTo(expected.getId());
            assertThat(actual.getContent()).isEqualTo(expected.getContent());
            assertThat(actual.getCreatorId()).isEqualTo(expected.getCreatorId());
            assertThat(actual.getBoardId()).isEqualTo(expected.getBoardId());
            assertThat(actual.getVersion()).isEqualTo(expected.getVersion());
        }
    }

    @Nested
    @DisplayName("PostByCreator Conversion Tests")
    class PostByCreatorConversionTest {

        @Test
        @DisplayName("fromPost should copy all fields correctly")
        void fromPostShouldCopyAllFields() {
            // Given
            Post post = createTestPost();

            // When
            PostByCreator result = PostByCreator.fromPost(post);

            // Then
            assertThat(result.getId()).isEqualTo(post.getId());
            assertThat(result.getCreatorId()).isEqualTo(post.getCreatorId());
            assertThat(result.getCreatedAt()).isEqualTo(post.getCreatedAt());
            assertThat(result.getContent()).isEqualTo(post.getContent());
            assertThat(result.getCreatorUsername()).isEqualTo(post.getCreatorUsername());
            assertThat(result.getCreatorEmail()).isEqualTo(post.getCreatorEmail());
            assertThat(result.getBoardId()).isEqualTo(post.getBoardId());
            assertThat(result.getBoardName()).isEqualTo(post.getBoardName());
            assertThat(result.getBoardOwnerId()).isEqualTo(post.getBoardOwnerId());
            assertThat(result.getBoardOwnerUsername()).isEqualTo(post.getBoardOwnerUsername());
            assertThat(result.getBoardOwnerEmail()).isEqualTo(post.getBoardOwnerEmail());
            assertThat(result.getVersion()).isEqualTo(post.getVersion());
        }

        @Test
        @DisplayName("toPost should convert back correctly")
        void toPostShouldConvertBackCorrectly() {
            // Given
            Post original = createTestPost();
            PostByCreator postByCreator = PostByCreator.fromPost(original);

            // When
            Post result = postByCreator.toPost();

            // Then
            assertThat(result.getId()).isEqualTo(original.getId());
            assertThat(result.getCreatorId()).isEqualTo(original.getCreatorId());
            assertThat(result.getContent()).isEqualTo(original.getContent());
            assertThat(result.getBoardId()).isEqualTo(original.getBoardId());
        }

        @Test
        @DisplayName("PostByBoard and PostByCreator should produce equivalent Posts")
        void postByBoardAndPostByCreatorShouldProduceEquivalentPosts() {
            // Given
            Post original = createTestPost();

            // When
            Post fromBoard = PostByBoard.fromPost(original).toPost();
            Post fromCreator = PostByCreator.fromPost(original).toPost();

            // Then
            assertThat(fromBoard.getId()).isEqualTo(fromCreator.getId());
            assertThat(fromBoard.getContent()).isEqualTo(fromCreator.getContent());
            assertThat(fromBoard.getCreatorId()).isEqualTo(fromCreator.getCreatorId());
            assertThat(fromBoard.getBoardId()).isEqualTo(fromCreator.getBoardId());
            assertThat(fromBoard.getVersion()).isEqualTo(fromCreator.getVersion());
        }

        private Post createTestPost() {
            Account creator = new Account("creator", "creator@test.com", "pass", false);
            Account owner = new Account("owner", "owner@test.com", "pass", true);
            Board board = new Board("Test Board", owner);

            Post post = new Post("Test content", creator, board);
            post.setVersion(2);
            return post;
        }
    }

    @Nested
    @DisplayName("BoardMember Conversion Tests")
    class BoardMemberConversionTest {

        @Test
        @DisplayName("fromAccount should create BoardMember with correct data")
        void fromAccountShouldCreateBoardMemberWithCorrectData() {
            // Given
            UUID boardId = UUID.randomUUID();
            Account account = new Account("testuser", "test@example.com", "password", false);
            Instant joinedAt = Instant.now();

            // When
            BoardMember result = BoardMember.fromAccount(boardId, account, joinedAt);

            // Then
            assertThat(result.getBoardId()).isEqualTo(boardId);
            assertThat(result.getAccountId()).isEqualTo(account.getId());
            assertThat(result.getAccountUsername()).isEqualTo(account.getUsername());
            assertThat(result.getAccountEmail()).isEqualTo(account.getEmail());
            assertThat(result.getJoinedAt()).isEqualTo(joinedAt);
        }

        @Test
        @DisplayName("Constructor should set all fields correctly")
        void constructorShouldSetAllFieldsCorrectly() {
            // Given
            UUID boardId = UUID.randomUUID();
            Account account = new Account("user", "user@test.com", "pass", false);
            Instant joinedAt = Instant.now();

            // When
            BoardMember result = new BoardMember(boardId, account, joinedAt);

            // Then
            assertThat(result.getBoardId()).isEqualTo(boardId);
            assertThat(result.getAccountId()).isEqualTo(account.getId());
            assertThat(result.getAccountUsername()).isEqualTo(account.getUsername());
            assertThat(result.getAccountEmail()).isEqualTo(account.getEmail());
            assertThat(result.getJoinedAt()).isEqualTo(joinedAt);
        }

        @Test
        @DisplayName("fromAccount factory method should be equivalent to constructor")
        void factoryMethodShouldBeEquivalentToConstructor() {
            // Given
            UUID boardId = UUID.randomUUID();
            Account account = new Account("user", "user@test.com", "pass", false);
            Instant joinedAt = Instant.now();

            // When
            BoardMember fromFactory = BoardMember.fromAccount(boardId, account, joinedAt);
            BoardMember fromConstructor = new BoardMember(boardId, account, joinedAt);

            // Then
            assertThat(fromFactory.getBoardId()).isEqualTo(fromConstructor.getBoardId());
            assertThat(fromFactory.getAccountId()).isEqualTo(fromConstructor.getAccountId());
            assertThat(fromFactory.getAccountUsername()).isEqualTo(fromConstructor.getAccountUsername());
            assertThat(fromFactory.getAccountEmail()).isEqualTo(fromConstructor.getAccountEmail());
            assertThat(fromFactory.getJoinedAt()).isEqualTo(fromConstructor.getJoinedAt());
        }
    }

    @Nested
    @DisplayName("Account Entity Tests")
    class AccountEntityTest {

        @Test
        @DisplayName("isAdmin should return true for ADMIN type")
        void isAdminShouldReturnTrueForAdminType() {
            // Given
            Account admin = new Account("admin", "admin@test.com", "pass", true);

            // Then
            assertThat(admin.isAdmin()).isTrue();
            assertThat(admin.getAccountType()).isEqualTo("ADMIN");
        }

        @Test
        @DisplayName("isAdmin should return false for USER type")
        void isAdminShouldReturnFalseForUserType() {
            // Given
            Account user = new Account("user", "user@test.com", "pass", false);

            // Then
            assertThat(user.isAdmin()).isFalse();
            assertThat(user.getAccountType()).isEqualTo("USER");
        }

        @Test
        @DisplayName("addBoardId should add to collection")
        void addBoardIdShouldAddToCollection() {
            // Given
            Account account = new Account("user", "user@test.com", "pass", false);
            UUID boardId = UUID.randomUUID();

            // When
            account.addBoardId(boardId);

            // Then
            assertThat(account.getBoardIds()).contains(boardId);
        }

        @Test
        @DisplayName("removeBoardId should remove from collection")
        void removeBoardIdShouldRemoveFromCollection() {
            // Given
            Account account = new Account("user", "user@test.com", "pass", false);
            UUID boardId = UUID.randomUUID();
            account.addBoardId(boardId);

            // When
            account.removeBoardId(boardId);

            // Then
            assertThat(account.getBoardIds()).doesNotContain(boardId);
        }

        @Test
        @DisplayName("setBoardIds with null should create empty set")
        void setBoardIdsWithNullShouldCreateEmptySet() {
            // Given
            Account account = new Account();

            // When
            account.setBoardIds(null);

            // Then
            assertThat(account.getBoardIds()).isNotNull().isEmpty();
        }
    }

    @Nested
    @DisplayName("Post Entity Tests")
    class PostEntityTest {

        @Test
        @DisplayName("Constructor should denormalize creator and board data")
        void constructorShouldDenormalizeCreatorAndBoardData() {
            // Given
            Account creator = new Account("creator", "creator@test.com", "pass", false);
            Account owner = new Account("owner", "owner@test.com", "pass", true);
            Board board = new Board("Test Board", owner);

            // When
            Post post = new Post("Test content", creator, board);

            // Then
            assertThat(post.getCreatorId()).isEqualTo(creator.getId());
            assertThat(post.getCreatorUsername()).isEqualTo(creator.getUsername());
            assertThat(post.getCreatorEmail()).isEqualTo(creator.getEmail());
            assertThat(post.getBoardId()).isEqualTo(board.getId());
            assertThat(post.getBoardName()).isEqualTo(board.getName());
            assertThat(post.getBoardOwnerId()).isEqualTo(board.getOwnerId());
            assertThat(post.getBoardOwnerUsername()).isEqualTo(board.getOwnerUsername());
            assertThat(post.getBoardOwnerEmail()).isEqualTo(board.getOwnerEmail());
        }

        @Test
        @DisplayName("Constructor should generate UUID and set createdAt")
        void constructorShouldGenerateUuidAndSetCreatedAt() {
            // Given
            Account creator = new Account("creator", "creator@test.com", "pass", false);
            Account owner = new Account("owner", "owner@test.com", "pass", true);
            Board board = new Board("Test Board", owner);

            // When
            Post post = new Post("Test content", creator, board);

            // Then
            assertThat(post.getId()).isNotNull();
            assertThat(post.getCreatedAt()).isNotNull();
            assertThat(post.getVersion()).isZero();
        }
    }

    @Nested
    @DisplayName("Comment Entity Tests")
    class CommentEntityTest {

        @Test
        @DisplayName("Constructor should denormalize creator data")
        void constructorShouldDenormalizeCreatorData() {
            // Given
            UUID postId = UUID.randomUUID();
            Account creator = new Account("creator", "creator@test.com", "pass", false);

            // When
            Comment comment = new Comment(postId, "Test comment", creator);

            // Then
            assertThat(comment.getPostId()).isEqualTo(postId);
            assertThat(comment.getContent()).isEqualTo("Test comment");
            assertThat(comment.getCreatorId()).isEqualTo(creator.getId());
            assertThat(comment.getCreatorUsername()).isEqualTo(creator.getUsername());
            assertThat(comment.getCreatorEmail()).isEqualTo(creator.getEmail());
        }

        @Test
        @DisplayName("Constructor should generate UUID and set createdAt")
        void constructorShouldGenerateUuidAndSetCreatedAt() {
            // Given
            UUID postId = UUID.randomUUID();
            Account creator = new Account("creator", "creator@test.com", "pass", false);

            // When
            Comment comment = new Comment(postId, "Test comment", creator);

            // Then
            assertThat(comment.getId()).isNotNull();
            assertThat(comment.getCreatedAt()).isNotNull();
            assertThat(comment.getVersion()).isZero();
        }
    }

    @Nested
    @DisplayName("Board Entity Tests")
    class BoardEntityTest {

        @Test
        @DisplayName("Constructor should denormalize owner data")
        void constructorShouldDenormalizeOwnerData() {
            // Given
            Account owner = new Account("owner", "owner@test.com", "pass", true);

            // When
            Board board = new Board("Test Board", owner);

            // Then
            assertThat(board.getName()).isEqualTo("Test Board");
            assertThat(board.getOwnerId()).isEqualTo(owner.getId());
            assertThat(board.getOwnerUsername()).isEqualTo(owner.getUsername());
            assertThat(board.getOwnerEmail()).isEqualTo(owner.getEmail());
        }

        @Test
        @DisplayName("Constructor should generate UUID and set createdAt")
        void constructorShouldGenerateUuidAndSetCreatedAt() {
            // Given
            Account owner = new Account("owner", "owner@test.com", "pass", true);

            // When
            Board board = new Board("Test Board", owner);

            // Then
            assertThat(board.getId()).isNotNull();
            assertThat(board.getCreatedAt()).isNotNull();
            assertThat(board.getVersion()).isZero();
        }
    }
}
