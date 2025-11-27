package org.example.Entities;

import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.List;

public class Board {
    private ObjectId id;
    private String name;
    private int version;
    private List<ObjectId> memberIds;

    public Board() {
        this.memberIds = new ArrayList<>();
        this.version = 0;
    }

    public Board(String name) {
        this.name = name;
        this.memberIds = new ArrayList<>();
        this.version = 0;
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

    public List<ObjectId> getMemberIds() {
        return memberIds;
    }

    public void setMemberIds(List<ObjectId> memberIds) {
        this.memberIds = memberIds;
    }

    public void addMemberId(ObjectId memberId) {
        if (!this.memberIds.contains(memberId)) {
            this.memberIds.add(memberId);
        }
    }

    public void removeMemberId(ObjectId memberId) {
        this.memberIds.remove(memberId);
    }
}
