package org.example.Entities;

import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public abstract class Account {
    private ObjectId id;
    private String email;
    private String password;
    private Instant createdAt;
    private int version;
    private final List<Board> boards = new ArrayList<>();

    public Account() {
        this.version = 0;
    }

    public Account(String email, String password) {
        this.email = email;
        this.password = password;
        this.version = 0;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public abstract String getAccountType();

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public List<Board> getBoards() {
        return boards;
    }

    public void clearAndAddAllBoards(List<Board> boards) {
        this.boards.clear();
        if (boards != null) {
            this.boards.addAll(boards);
        }
    }

    public void addBoard(Board board) {
        if (this.boards.stream().noneMatch(b -> b.getId().equals(board.getId()))) {
            this.boards.add(board);
        }
    }

    public void removeBoard(ObjectId boardId) {
        this.boards.removeIf(b -> b.getId().equals(boardId));
    }
}
