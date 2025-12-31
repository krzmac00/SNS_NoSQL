package org.example.Entities;

import com.datastax.oss.driver.api.mapper.annotations.ClusteringColumn;
import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;

import java.time.Instant;
import java.util.UUID;

@Entity
@CqlName("comments")
public class Comment {
    @PartitionKey
    @CqlName("post_id")
    private UUID postId;

    @ClusteringColumn(0)
    @CqlName("created_at")
    private Instant createdAt;

    @ClusteringColumn(1)
    private UUID id;

    private String content;

    @CqlName("creator_id")
    private UUID creatorId;

    @CqlName("creator_username")
    private String creatorUsername;

    @CqlName("creator_email")
    private String creatorEmail;

    private int version;

    public Comment() {
        this.version = 0;
    }

    public Comment(UUID postId, String content, Account creator) {
        this.postId = postId;
        this.id = UUID.randomUUID();
        this.content = content;
        this.creatorId = creator.getId();
        this.creatorUsername = creator.getUsername();
        this.creatorEmail = creator.getEmail();
        this.createdAt = Instant.now();
        this.version = 0;
    }

    public UUID getPostId() {
        return postId;
    }

    public void setPostId(UUID postId) {
        this.postId = postId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public UUID getCreatorId() {
        return creatorId;
    }

    public void setCreatorId(UUID creatorId) {
        this.creatorId = creatorId;
    }

    public String getCreatorUsername() {
        return creatorUsername;
    }

    public void setCreatorUsername(String creatorUsername) {
        this.creatorUsername = creatorUsername;
    }

    public String getCreatorEmail() {
        return creatorEmail;
    }

    public void setCreatorEmail(String creatorEmail) {
        this.creatorEmail = creatorEmail;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }
}
