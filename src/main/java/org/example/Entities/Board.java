package org.example.Entities;

import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class Board {
    private ObjectId id;
    private String name;
    private Account owner;
    private Instant createdAt;
    private int version;
    private final List<Account> members = new ArrayList<>();

    public Board() {
        this.version = 0;
    }

    public Board(String name, Account owner) {
        this.name = name;
        this.owner = owner;
        this.version = 0;
    }

    public Account getOwner() {
        return owner;
    }

    public void setOwner(Account owner) {
        this.owner = owner;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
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

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public List<Account> getMembers() {
        return members;
    }

    public void clearAndAddAllMembers(List<Account> members) {
        this.members.clear();
        if (members != null) {
            this.members.addAll(members);
        }
    }

    public void addMember(Account member) {
        if (this.members.stream().noneMatch(m -> m.getId().equals(member.getId()))) {
            this.members.add(member);
        }
    }

    public void removeMember(ObjectId memberId) {
        this.members.removeIf(m -> m.getId().equals(memberId));
    }
}
