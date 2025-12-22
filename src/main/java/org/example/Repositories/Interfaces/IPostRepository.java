package org.example.Repositories.Interfaces;

import org.bson.types.ObjectId;
import org.example.Entities.Account;
import org.example.Entities.Board;
import org.example.Entities.Comment;
import org.example.Entities.Post;

import java.util.List;

public interface IPostRepository {
    void create(Post post);
    Post getById(ObjectId id);
    List<Post> getAll();
    boolean update(Post post);
    boolean delete(ObjectId id);

    List<Post> getByBoard(Board board);
    List<Post> getByCreator(Account creator);

    boolean addComment(ObjectId postId, Comment comment);
    boolean updateComment(ObjectId postId, ObjectId commentId, String content);
    boolean deleteComment(ObjectId postId, ObjectId commentId);

    boolean deleteByBoard(Board board);
    boolean deleteByCreator(Account creator);
}
