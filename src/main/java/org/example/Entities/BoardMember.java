package org.example.Entities;

import com.datastax.oss.driver.api.mapper.annotations.ClusteringColumn;
import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;

import java.time.Instant;
import java.util.UUID;

@Entity
@CqlName("board_members")
public class BoardMember {
    @PartitionKey
    @CqlName("board_id")
    private UUID boardId;

    @ClusteringColumn
    @CqlName("account_id")
    private UUID accountId;

    @CqlName("account_username")
    private String accountUsername;

    @CqlName("account_email")
    private String accountEmail;

    @CqlName("joined_at")
    private Instant joinedAt;

    public BoardMember() {
    }

    public BoardMember(UUID boardId, Account account, Instant joinedAt) {
        this.boardId = boardId;
        this.accountId = account.getId();
        this.accountUsername = account.getUsername();
        this.accountEmail = account.getEmail();
        this.joinedAt = joinedAt;
    }

    public static BoardMember fromAccount(UUID boardId, Account account, Instant joinedAt) {
        return new BoardMember(boardId, account, joinedAt);
    }

    public UUID getBoardId() {
        return boardId;
    }

    public void setBoardId(UUID boardId) {
        this.boardId = boardId;
    }

    public UUID getAccountId() {
        return accountId;
    }

    public void setAccountId(UUID accountId) {
        this.accountId = accountId;
    }

    public String getAccountUsername() {
        return accountUsername;
    }

    public void setAccountUsername(String accountUsername) {
        this.accountUsername = accountUsername;
    }

    public String getAccountEmail() {
        return accountEmail;
    }

    public void setAccountEmail(String accountEmail) {
        this.accountEmail = accountEmail;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(Instant joinedAt) {
        this.joinedAt = joinedAt;
    }
}
