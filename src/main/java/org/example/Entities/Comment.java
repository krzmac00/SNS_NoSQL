package org.example.Entities;

import org.bson.types.ObjectId;

import java.time.Instant;

public class Comment {
    private ObjectId id;
    private String content;
    private Account creator;
    private Instant createdAt;
    private int version;

    public Comment() {
        this.id = new ObjectId();
        this.version = 0;
    }

    public Comment(String content, Account creator) {
        this.id = new ObjectId();
        this.content = content;
        this.creator = creator;
        this.version = 0;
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

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Account getCreator() {
        return creator;
    }

    public void setCreator(Account creator) {
        this.creator = creator;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }
}
