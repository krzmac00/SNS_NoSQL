package org.example.Entities;

import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@CqlName("accounts")
public class Account {
    @PartitionKey
    private UUID id;

    private String username;
    private String email;
    private String password;

    @CqlName("account_type")
    private String accountType;

    @CqlName("created_at")
    private Instant createdAt;

    private int version;

    @CqlName("board_ids")
    private Set<UUID> boardIds = new HashSet<>();

    @CqlName("post_ids")
    private Set<UUID> postIds = new HashSet<>();

    @CqlName("comment_ids")
    private Set<UUID> commentIds = new HashSet<>();

    public Account() {
        this.version = 0;
    }

    public Account(String username, String email, String password, boolean isAdmin) {
        this.id = UUID.randomUUID();
        this.username = username;
        this.email = email;
        this.password = password;
        this.accountType = isAdmin ? "ADMIN" : "USER";
        this.createdAt = Instant.now();
        this.version = 0;
    }

    public boolean isAdmin() {
        return "ADMIN".equals(accountType);
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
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

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {
        this.accountType = accountType;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public Set<UUID> getBoardIds() {
        return boardIds;
    }

    public void setBoardIds(Set<UUID> boardIds) {
        this.boardIds = boardIds != null ? boardIds : new HashSet<>();
    }

    public void addBoardId(UUID boardId) {
        if (this.boardIds == null) {
            this.boardIds = new HashSet<>();
        }
        this.boardIds.add(boardId);
    }

    public void removeBoardId(UUID boardId) {
        if (this.boardIds != null) {
            this.boardIds.remove(boardId);
        }
    }

    public Set<UUID> getPostIds() {
        return postIds;
    }

    public void setPostIds(Set<UUID> postIds) {
        this.postIds = postIds != null ? postIds : new HashSet<>();
    }

    public void addPostId(UUID postId) {
        if (this.postIds == null) {
            this.postIds = new HashSet<>();
        }
        this.postIds.add(postId);
    }

    public void removePostId(UUID postId) {
        if (this.postIds != null) {
            this.postIds.remove(postId);
        }
    }

    public Set<UUID> getCommentIds() {
        return commentIds;
    }

    public void setCommentIds(Set<UUID> commentIds) {
        this.commentIds = commentIds != null ? commentIds : new HashSet<>();
    }

    public void addCommentId(UUID commentId) {
        if (this.commentIds == null) {
            this.commentIds = new HashSet<>();
        }
        this.commentIds.add(commentId);
    }

    public void removeCommentId(UUID commentId) {
        if (this.commentIds != null) {
            this.commentIds.remove(commentId);
        }
    }
}
