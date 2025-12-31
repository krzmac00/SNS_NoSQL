package org.example.Repositories.Interfaces;

import org.example.Entities.Board;
import org.example.Entities.BoardMember;

import java.util.List;
import java.util.UUID;

public interface IBoardRepository extends AutoCloseable {
    void create(Board board);
    Board getById(UUID id);
    List<Board> getAll();
    boolean update(Board board);
    boolean delete(UUID id);
    void addMember(UUID boardId, BoardMember member);
    void removeMember(UUID boardId, UUID accountId);
    List<BoardMember> getMembers(UUID boardId);
    boolean isMember(UUID boardId, UUID accountId);

    @Override
    void close();
}
