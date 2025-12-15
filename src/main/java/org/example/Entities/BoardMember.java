package org.example.Entities;

import java.time.Instant;

public class BoardMember {
    private AccountSnapshot account;
    private Instant joinedAt;

    public BoardMember() {
    }

    public BoardMember(AccountSnapshot account, Instant joinedAt) {
        this.account = account;
        this.joinedAt = joinedAt;
    }

    public static BoardMember fromAccount(Account account, Instant joinedAt) {
        return new BoardMember(AccountSnapshot.fromAccount(account), joinedAt);
    }

    public AccountSnapshot getAccount() {
        return account;
    }

    public void setAccount(AccountSnapshot account) {
        this.account = account;
    }

    public Instant getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(Instant joinedAt) {
        this.joinedAt = joinedAt;
    }
}
