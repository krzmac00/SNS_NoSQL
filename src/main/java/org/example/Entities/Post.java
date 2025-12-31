package org.example.Entities;

import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;

import java.time.Instant;
import java.util.UUID;

@Entity
@CqlName("posts")
public class Post {
    @PartitionKey
    private UUID id;

    private String content;

    @CqlName("creator_id")
    private UUID creatorId;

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

    @CqlName("created_at")
    private Instant createdAt;

    private int version;

    public Post() {
        this.version = 0;
    }

    public Post(String content, Account creator, Board board) {
        this.id = UUID.randomUUID();
        this.content = content;
        this.creatorId = creator.getId();
        this.creatorUsername = creator.getUsername();
        this.creatorEmail = creator.getEmail();
        this.boardId = board.getId();
        this.boardName = board.getName();
        this.boardOwnerId = board.getOwnerId();
        this.boardOwnerUsername = board.getOwnerUsername();
        this.boardOwnerEmail = board.getOwnerEmail();
        this.createdAt = Instant.now();
        this.version = 0;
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
}
