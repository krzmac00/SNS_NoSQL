package org.example.Entities;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "accountType")
@JsonSubTypes({
        @JsonSubTypes.Type(value = User.class, name = "USER"),
        @JsonSubTypes.Type(value = Admin.class, name = "ADMIN")
})
public abstract class Account {
    private ObjectId id;
    private String username;
    private String email;
    private String password;
    private Instant createdAt;
    private int version;
    private final List<ObjectId> boardIds = new ArrayList<>();
    private final List<ObjectId> postIds = new ArrayList<>();
    private final List<ObjectId> commentIds = new ArrayList<>();

    public Account() {
        this.version = 0;
    }

    public Account(String username, String email, String password) {
        this.username = username;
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

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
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

    public List<ObjectId> getBoardIds() {
        return boardIds;
    }

    public void clearAndAddAllBoardIds(List<ObjectId> boardIds) {
        this.boardIds.clear();
        if (boardIds != null) {
            this.boardIds.addAll(boardIds);
        }
    }

    public void addBoardId(ObjectId boardId) {
        if (!this.boardIds.contains(boardId)) {
            this.boardIds.add(boardId);
        }
    }

    public void removeBoardId(ObjectId boardId) {
        this.boardIds.remove(boardId);
    }

    public List<ObjectId> getPostIds() {
        return postIds;
    }

    public void clearAndAddAllPostIds(List<ObjectId> postIds) {
        this.postIds.clear();
        if (postIds != null) {
            this.postIds.addAll(postIds);
        }
    }

    public void addPostId(ObjectId postId) {
        if (!this.postIds.contains(postId)) {
            this.postIds.add(postId);
        }
    }

    public void removePostId(ObjectId postId) {
        this.postIds.remove(postId);
    }

    public List<ObjectId> getCommentIds() {
        return commentIds;
    }

    public void clearAndAddAllCommentIds(List<ObjectId> commentIds) {
        this.commentIds.clear();
        if (commentIds != null) {
            this.commentIds.addAll(commentIds);
        }
    }

    public void addCommentId(ObjectId commentId) {
        if (!this.commentIds.contains(commentId)) {
            this.commentIds.add(commentId);
        }
    }

    public void removeCommentId(ObjectId commentId) {
        this.commentIds.remove(commentId);
    }
}
