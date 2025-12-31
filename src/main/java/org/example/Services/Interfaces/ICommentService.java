package org.example.Services.Interfaces;

import org.example.Entities.Comment;

import java.util.Optional;
import java.util.UUID;

public interface ICommentService {
    Optional<Comment> addComment(UUID postId, UUID accountId, String content);
    boolean deleteComment(UUID postId, UUID commentId, UUID accountId);
    boolean updateComment(UUID postId, UUID commentId, String content, UUID accountId);
}
