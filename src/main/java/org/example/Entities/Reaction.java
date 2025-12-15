package org.example.Entities;

import java.time.Instant;

public class Reaction {
    private AccountSnapshot account;
    private Instant leftAt;
    private ReactionType reactionType;

    public Reaction() {
    }

    public Reaction(AccountSnapshot account, Instant leftAt, ReactionType reactionType) {
        this.account = account;
        this.leftAt = leftAt;
        this.reactionType = reactionType;
    }

    public static Reaction create(Account account, ReactionType reactionType) {
        return new Reaction(AccountSnapshot.fromAccount(account), Instant.now(), reactionType);
    }

    public AccountSnapshot getAccount() {
        return account;
    }

    public void setAccount(AccountSnapshot account) {
        this.account = account;
    }

    public Instant getLeftAt() {
        return leftAt;
    }

    public void setLeftAt(Instant leftAt) {
        this.leftAt = leftAt;
    }

    public ReactionType getReactionType() {
        return reactionType;
    }

    public void setReactionType(ReactionType reactionType) {
        this.reactionType = reactionType;
    }
}
