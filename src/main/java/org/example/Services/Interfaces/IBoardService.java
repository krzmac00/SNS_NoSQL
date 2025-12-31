package org.example.Services.Interfaces;

import org.example.Entities.Board;
import org.example.Entities.BoardMember;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IBoardService {
    Optional<Board> createBoard(String name, UUID ownerId);
    boolean deleteBoard(UUID boardId, UUID accountId);
    boolean updateBoard(Board board);
    Optional<Board> getBoardById(UUID boardId);
    List<Board> getAllBoards();
    boolean addUserToBoard(UUID boardId, UUID accountId);
    boolean removeUserFromBoard(UUID boardId, UUID accountId);
    List<BoardMember> getBoardMembers(UUID boardId);
}
