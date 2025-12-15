package org.example.Services.Interfaces;

import org.bson.types.ObjectId;
import org.example.Entities.Board;

import java.util.List;
import java.util.Optional;

public interface IBoardService {
    Optional<Board> createBoard(String name, ObjectId ownerId);
    boolean deleteBoard(ObjectId boardId, ObjectId accountId);
    boolean updateBoard(Board board);
    Optional<Board> getBoardById(ObjectId boardId);
    List<Board> getAllBoards();
    boolean addUserToBoard(ObjectId boardId, ObjectId accountId);
    boolean removeUserFromBoard(ObjectId boardId, ObjectId accountId);
}
