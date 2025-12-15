package org.example.Entities;

import org.bson.types.ObjectId;

public class BoardSnapshot {
    private ObjectId id;
    private String name;
    private AccountSnapshot owner;

    public BoardSnapshot() {
    }

    public BoardSnapshot(ObjectId id, String name, AccountSnapshot owner) {
        this.id = id;
        this.name = name;
        this.owner = owner;
    }

    public static BoardSnapshot fromBoard(Board board) {
        return new BoardSnapshot(board.getId(), board.getName(), board.getOwner());
    }

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public AccountSnapshot getOwner() {
        return owner;
    }

    public void setOwner(AccountSnapshot owner) {
        this.owner = owner;
    }
}
