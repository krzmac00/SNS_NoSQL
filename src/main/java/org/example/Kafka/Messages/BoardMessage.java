package org.example.Kafka.Messages;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.example.Entities.Board;

import java.time.Instant;
import java.util.UUID;

public class BoardMessage {
    @JsonProperty("messageId")
    private String messageId;

    @JsonProperty("timestamp")
    private Instant timestamp;

    @JsonProperty("eventType")
    private String eventType;

    @JsonProperty("board")
    private BoardData board;

    public BoardMessage() {
    }

    public BoardMessage(String messageId, Instant timestamp, String eventType, BoardData board) {
        this.messageId = messageId;
        this.timestamp = timestamp;
        this.eventType = eventType;
        this.board = board;
    }

    public static BoardMessage fromBoard(Board board) {
        AccountSnapshotData ownerData = new AccountSnapshotData(
                board.getOwner().getId().toHexString(),
                board.getOwner().getUsername(),
                board.getOwner().getEmail()
        );

        BoardData boardData = new BoardData(
                board.getId().toHexString(),
                board.getName(),
                ownerData,
                board.getCreatedAt(),
                board.getVersion()
        );

        return new BoardMessage(
                UUID.randomUUID().toString(),
                Instant.now(),
                "BOARD_CREATED",
                boardData
        );
    }

    public String toJson() throws JsonProcessingException {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        return mapper.writeValueAsString(this);
    }

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public BoardData getBoard() {
        return board;
    }

    public void setBoard(BoardData board) {
        this.board = board;
    }

    public static class BoardData {
        @JsonProperty("id")
        private String id;

        @JsonProperty("name")
        private String name;

        @JsonProperty("owner")
        private AccountSnapshotData owner;

        @JsonProperty("createdAt")
        private Instant createdAt;

        @JsonProperty("version")
        private int version;

        public BoardData() {
        }

        public BoardData(String id, String name, AccountSnapshotData owner, Instant createdAt, int version) {
            this.id = id;
            this.name = name;
            this.owner = owner;
            this.createdAt = createdAt;
            this.version = version;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public AccountSnapshotData getOwner() {
            return owner;
        }

        public void setOwner(AccountSnapshotData owner) {
            this.owner = owner;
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

    public static class AccountSnapshotData {
        @JsonProperty("id")
        private String id;

        @JsonProperty("username")
        private String username;

        @JsonProperty("email")
        private String email;

        public AccountSnapshotData() {
        }

        public AccountSnapshotData(String id, String username, String email) {
            this.id = id;
            this.username = username;
            this.email = email;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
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
    }
}
