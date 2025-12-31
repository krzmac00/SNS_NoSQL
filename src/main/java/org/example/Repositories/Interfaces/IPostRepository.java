package org.example.Repositories.Interfaces;

import org.example.Entities.Comment;
import org.example.Entities.Post;

import java.util.List;
import java.util.UUID;

public interface IPostRepository extends AutoCloseable {
    void create(Post post);
    Post getById(UUID id);
    List<Post> getAll();
    List<Post> getByBoardId(UUID boardId);
    List<Post> getByCreatorId(UUID creatorId);
    boolean update(Post post);
    boolean delete(UUID id);
    void deleteByBoardId(UUID boardId);
    boolean addComment(UUID postId, Comment comment);
    boolean deleteComment(UUID postId, UUID commentId);
    boolean updateComment(UUID postId, UUID commentId, String content);
    List<Comment> getCommentsByPostId(UUID postId);

    @Override
    void close();
}
