package org.example.Entities;

import com.datastax.oss.driver.api.mapper.annotations.ClusteringColumn;
import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;

import java.time.Instant;
import java.util.UUID;

@Entity
@CqlName("posts_by_creator")
public class PostByCreator {
    @PartitionKey
    @CqlName("creator_id")
    private UUID creatorId;

    @ClusteringColumn(0)
    @CqlName("created_at")
    private Instant createdAt;

    @ClusteringColumn(1)
    private UUID id;

    private String content;

    @CqlName("creator_username")
    private String creatorUsername;

    @CqlName("creator_email")
    private String creatorEmail;

    @CqlName("board_id")
    private UUID boardId;

    @CqlName("board_name")
    private String boardName;

    @CqlName("board_owner_id")
    private UUID boardOwnerId;

    @CqlName("board_owner_username")
    private String boardOwnerUsername;

    @CqlName("board_owner_email")
    private String boardOwnerEmail;

    private int version;

    public PostByCreator() {
    }

    public static PostByCreator fromPost(Post post) {
        PostByCreator pbc = new PostByCreator();
        pbc.setCreatorId(post.getCreatorId());
        pbc.setCreatedAt(post.getCreatedAt());
        pbc.setId(post.getId());
        pbc.setContent(post.getContent());
        pbc.setCreatorUsername(post.getCreatorUsername());
        pbc.setCreatorEmail(post.getCreatorEmail());
        pbc.setBoardId(post.getBoardId());
        pbc.setBoardName(post.getBoardName());
        pbc.setBoardOwnerId(post.getBoardOwnerId());
        pbc.setBoardOwnerUsername(post.getBoardOwnerUsername());
        pbc.setBoardOwnerEmail(post.getBoardOwnerEmail());
        pbc.setVersion(post.getVersion());
        return pbc;
    }

    public Post toPost() {
        Post post = new Post();
        post.setId(this.id);
        post.setCreatorId(this.creatorId);
        post.setCreatedAt(this.createdAt);
        post.setContent(this.content);
        post.setCreatorUsername(this.creatorUsername);
        post.setCreatorEmail(this.creatorEmail);
        post.setBoardId(this.boardId);
        post.setBoardName(this.boardName);
        post.setBoardOwnerId(this.boardOwnerId);
        post.setBoardOwnerUsername(this.boardOwnerUsername);
        post.setBoardOwnerEmail(this.boardOwnerEmail);
        post.setVersion(this.version);
        return post;
    }

    public UUID getCreatorId() {
        return creatorId;
    }

    public void setCreatorId(UUID creatorId) {
        this.creatorId = creatorId;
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

    public UUID getBoardId() {
        return boardId;
    }

    public void setBoardId(UUID boardId) {
        this.boardId = boardId;
    }

    public String getBoardName() {
        return boardName;
    }

    public void setBoardName(String boardName) {
        this.boardName = boardName;
    }

    public UUID getBoardOwnerId() {
        return boardOwnerId;
    }

    public void setBoardOwnerId(UUID boardOwnerId) {
        this.boardOwnerId = boardOwnerId;
    }

    public String getBoardOwnerUsername() {
        return boardOwnerUsername;
    }

    public void setBoardOwnerUsername(String boardOwnerUsername) {
        this.boardOwnerUsername = boardOwnerUsername;
    }

    public String getBoardOwnerEmail() {
        return boardOwnerEmail;
    }

    public void setBoardOwnerEmail(String boardOwnerEmail) {
        this.boardOwnerEmail = boardOwnerEmail;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }
}
