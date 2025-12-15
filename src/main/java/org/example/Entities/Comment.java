package org.example.Entities;

import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class Comment {
    private ObjectId id;
    private String content;
    private AccountSnapshot creator;
    private Instant createdAt;
    private int version;
    private final List<Reaction> reactions = new ArrayList<>();

    public Comment() {
        this.id = new ObjectId();
        this.version = 0;
    }

    public Comment(String content, AccountSnapshot creator) {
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

    public AccountSnapshot getCreator() {
        return creator;
    }

    public void setCreator(AccountSnapshot creator) {
        this.creator = creator;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public List<Reaction> getReactions() {
        return reactions;
    }

    public void clearAndAddAllReactions(List<Reaction> reactions) {
        this.reactions.clear();
        if (reactions != null) {
            this.reactions.addAll(reactions);
        }
    }

    public void addReaction(Reaction reaction) {
        this.reactions.removeIf(r -> r.getAccount().getId().equals(reaction.getAccount().getId()));
        this.reactions.add(reaction);
    }

    public void removeReaction(ObjectId accountId) {
        this.reactions.removeIf(r -> r.getAccount().getId().equals(accountId));
    }
}
