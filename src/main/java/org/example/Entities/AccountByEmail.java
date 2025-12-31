package org.example.Entities;

import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@CqlName("accounts_by_email")
public class AccountByEmail {
    @PartitionKey
    private String email;

    private UUID id;
    private String username;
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

    public AccountByEmail() {
    }

    public static AccountByEmail fromAccount(Account account) {
        AccountByEmail abe = new AccountByEmail();
        abe.setEmail(account.getEmail());
        abe.setId(account.getId());
        abe.setUsername(account.getUsername());
        abe.setPassword(account.getPassword());
        abe.setAccountType(account.getAccountType());
        abe.setCreatedAt(account.getCreatedAt());
        abe.setVersion(account.getVersion());
        abe.setBoardIds(account.getBoardIds() != null ? new HashSet<>(account.getBoardIds()) : new HashSet<>());
        abe.setPostIds(account.getPostIds() != null ? new HashSet<>(account.getPostIds()) : new HashSet<>());
        abe.setCommentIds(account.getCommentIds() != null ? new HashSet<>(account.getCommentIds()) : new HashSet<>());
        return abe;
    }

    public Account toAccount() {
        Account account = new Account();
        account.setId(this.id);
        account.setUsername(this.username);
        account.setEmail(this.email);
        account.setPassword(this.password);
        account.setAccountType(this.accountType);
        account.setCreatedAt(this.createdAt);
        account.setVersion(this.version);
        account.setBoardIds(this.boardIds != null ? new HashSet<>(this.boardIds) : new HashSet<>());
        account.setPostIds(this.postIds != null ? new HashSet<>(this.postIds) : new HashSet<>());
        account.setCommentIds(this.commentIds != null ? new HashSet<>(this.commentIds) : new HashSet<>());
        return account;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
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

    public Set<UUID> getPostIds() {
        return postIds;
    }

    public void setPostIds(Set<UUID> postIds) {
        this.postIds = postIds != null ? postIds : new HashSet<>();
    }

    public Set<UUID> getCommentIds() {
        return commentIds;
    }

    public void setCommentIds(Set<UUID> commentIds) {
        this.commentIds = commentIds != null ? commentIds : new HashSet<>();
    }
}
