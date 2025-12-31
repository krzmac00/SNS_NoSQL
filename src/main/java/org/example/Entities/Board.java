package org.example.Entities;

import com.datastax.oss.driver.api.mapper.annotations.CqlName;
import com.datastax.oss.driver.api.mapper.annotations.Entity;
import com.datastax.oss.driver.api.mapper.annotations.PartitionKey;

import java.time.Instant;
import java.util.UUID;

@Entity
@CqlName("boards")
public class Board {
    @PartitionKey
    private UUID id;

    private String name;

    @CqlName("owner_id")
    private UUID ownerId;

    @CqlName("owner_username")
    private String ownerUsername;

    @CqlName("owner_email")
    private String ownerEmail;

    @CqlName("created_at")
    private Instant createdAt;

    private int version;

    public Board() {
        this.version = 0;
    }

    public Board(String name, Account owner) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.ownerId = owner.getId();
        this.ownerUsername = owner.getUsername();
        this.ownerEmail = owner.getEmail();
        this.createdAt = Instant.now();
        this.version = 0;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(UUID ownerId) {
        this.ownerId = ownerId;
    }

    public String getOwnerUsername() {
        return ownerUsername;
    }

    public void setOwnerUsername(String ownerUsername) {
        this.ownerUsername = ownerUsername;
    }

    public String getOwnerEmail() {
        return ownerEmail;
    }

    public void setOwnerEmail(String ownerEmail) {
        this.ownerEmail = ownerEmail;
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
