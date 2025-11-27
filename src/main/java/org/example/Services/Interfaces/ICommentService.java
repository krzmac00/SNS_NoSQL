package org.example.Services.Interfaces;

import org.bson.types.ObjectId;
import org.example.Entities.Comment;

import java.util.Optional;

public interface ICommentService {
    Optional<Comment> addComment(ObjectId postId, ObjectId accountId, String content);
    boolean deleteComment(ObjectId postId, ObjectId commentId, ObjectId accountId);
    boolean updateComment(ObjectId postId, ObjectId commentId, String content, ObjectId accountId);
}
