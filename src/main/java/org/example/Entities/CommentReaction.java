package org.example.Entities;

import com.datastax.oss.driver.api.mapper.annotations.ClusteringColumn;
import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;

import java.time.Instant;
import java.util.UUID;

@Entity
@CqlName("comment_reactions")
public class CommentReaction {
    @PartitionKey(0)
    @CqlName("post_id")
    private UUID postId;

    @PartitionKey(1)
    @CqlName("comment_id")
    private UUID commentId;

    @ClusteringColumn
    @CqlName("account_id")
    private UUID accountId;

    @CqlName("account_username")
    private String accountUsername;

    @CqlName("account_email")
    private String accountEmail;

    @CqlName("reaction_type")
    private String reactionType;

    @CqlName("left_at")
    private Instant leftAt;

    public CommentReaction() {
    }

    public CommentReaction(UUID postId, UUID commentId, Account account, ReactionType type) {
        this.postId = postId;
        this.commentId = commentId;
        this.accountId = account.getId();
        this.accountUsername = account.getUsername();
        this.accountEmail = account.getEmail();
        this.reactionType = type.name();
        this.leftAt = Instant.now();
    }

    public UUID getPostId() {
        return postId;
    }

    public void setPostId(UUID postId) {
        this.postId = postId;
    }

    public UUID getCommentId() {
        return commentId;
    }

    public void setCommentId(UUID commentId) {
        this.commentId = commentId;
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

    public String getReactionType() {
        return reactionType;
    }

    public void setReactionType(String reactionType) {
        this.reactionType = reactionType;
    }

    public Instant getLeftAt() {
        return leftAt;
    }

    public void setLeftAt(Instant leftAt) {
        this.leftAt = leftAt;
    }
}
