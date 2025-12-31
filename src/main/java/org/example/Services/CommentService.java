package org.example.Services;

import org.example.Entities.Account;
import org.example.Entities.Comment;
import org.example.Entities.Post;
import org.example.Repositories.CassandraAccountRepository;
import org.example.Repositories.CassandraPostRepository;
import org.example.Services.Interfaces.ICommentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class CommentService implements ICommentService {
    private static final Logger logger = LoggerFactory.getLogger(CommentService.class);
    private final CassandraPostRepository postRepository;
    private final CassandraAccountRepository accountRepository;

    public CommentService(CassandraPostRepository postRepository, CassandraAccountRepository accountRepository) {
        this.postRepository = postRepository;
        this.accountRepository = accountRepository;
    }

    @Override
    public Optional<Comment> addComment(UUID postId, UUID accountId, String content) {
        try {
            Post post = postRepository.getById(postId);
            Account account = accountRepository.getById(accountId);

            if (post == null || account == null) {
                logger.warn("Post or account not found");
                return Optional.empty();
            }

            Comment comment = new Comment(postId, content, account);
            comment.setCreatedAt(Instant.now());
            boolean added = postRepository.addComment(postId, comment);

            if (added) {
                logger.info("Added comment {} to post {}", comment.getId(), postId);
                return Optional.of(comment);
            }
            return Optional.empty();
        } catch (Exception e) {
            logger.error("Error adding comment: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public boolean deleteComment(UUID postId, UUID commentId, UUID accountId) {
        try {
            Post post = postRepository.getById(postId);
            Account account = accountRepository.getById(accountId);

            if (post == null || account == null) {
                logger.warn("Post or account not found");
                return false;
            }

            // Find the comment and verify ownership
            List<Comment> comments = postRepository.getCommentsByPostId(postId);
            Optional<Comment> commentOpt = comments.stream()
                    .filter(c -> c.getId().equals(commentId))
                    .findFirst();

            if (commentOpt.isEmpty()) {
                logger.warn("Comment {} not found in post {}", commentId, postId);
                return false;
            }

            Comment comment = commentOpt.get();
            if (!comment.getCreatorId().equals(accountId)) {
                logger.warn("Account {} is not the creator of comment {}", accountId, commentId);
                return false;
            }

            boolean deleted = postRepository.deleteComment(postId, commentId);
            if (deleted) {
                logger.info("Deleted comment {} from post {}", commentId, postId);
            }
            return deleted;
        } catch (Exception e) {
            logger.error("Error deleting comment: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean updateComment(UUID postId, UUID commentId, String content, UUID accountId) {
        try {
            Post post = postRepository.getById(postId);
            Account account = accountRepository.getById(accountId);

            if (post == null || account == null) {
                logger.warn("Post or account not found");
                return false;
            }

            // Find the comment and verify ownership
            List<Comment> comments = postRepository.getCommentsByPostId(postId);
            Optional<Comment> commentOpt = comments.stream()
                    .filter(c -> c.getId().equals(commentId))
                    .findFirst();

            if (commentOpt.isEmpty()) {
                logger.warn("Comment {} not found in post {}", commentId, postId);
                return false;
            }

            Comment comment = commentOpt.get();
            if (!comment.getCreatorId().equals(accountId)) {
                logger.warn("Account {} is not the creator of comment {}", accountId, commentId);
                return false;
            }

            boolean updated = postRepository.updateComment(postId, commentId, content);
            if (updated) {
                logger.info("Updated comment {} in post {}", commentId, postId);
            }
            return updated;
        } catch (Exception e) {
            logger.error("Error updating comment: {}", e.getMessage());
            return false;
        }
    }
}
