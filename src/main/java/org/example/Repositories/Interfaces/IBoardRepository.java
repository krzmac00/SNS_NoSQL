package org.example.Repositories.Interfaces;

import org.bson.types.ObjectId;
import org.example.Entities.Board;
import org.example.Entities.BoardMember;
import org.example.Entities.Post;

import java.util.List;

public interface IBoardRepository {
    void create(Board board);
    Board getById(ObjectId id);
    List<Board> getAll();
    boolean update(Board board);
    boolean delete(ObjectId id);

    boolean addMember(ObjectId boardId, BoardMember member);
    boolean removeMember(ObjectId boardId, ObjectId accountId);
    boolean addPost(ObjectId boardId, Post post);
    boolean removePost(ObjectId boardId, ObjectId postId);

    List<Board> getBoardsByMember(ObjectId accountId);
    List<Board> getBoardsByOwner(ObjectId ownerId);
}
