package org.example.Entities;

import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class Post {
    private ObjectId id;
    private String content;
    private AccountSnapshot creator;
    private BoardSnapshot board;
    private Instant createdAt;
    private int version;
    private final List<Comment> comments = new ArrayList<>();
    private final List<Reaction> reactions = new ArrayList<>();

    public Post() {
        this.version = 0;
    }

    public Post(String content, AccountSnapshot creator, BoardSnapshot board) {
        this.content = content;
        this.creator = creator;
        this.board = board;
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

    public BoardSnapshot getBoard() {
        return board;
    }

    public void setBoard(BoardSnapshot board) {
        this.board = board;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public List<Comment> getComments() {
        return comments;
    }

    public void clearAndAddAllComments(List<Comment> comments) {
        this.comments.clear();
        if (comments != null) {
            this.comments.addAll(comments);
        }
    }

    public void addComment(Comment comment) {
        this.comments.add(comment);
    }

    public void removeComment(ObjectId commentId) {
        this.comments.removeIf(c -> c.getId().equals(commentId));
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
