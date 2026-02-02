package org.example.Kafka.Messages;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.example.Entities.Post;

import java.time.Instant;
import java.util.UUID;

public class PostMessage {
    @JsonProperty("messageId")
    private String messageId;

    @JsonProperty("timestamp")
    private Instant timestamp;

    @JsonProperty("eventType")
    private String eventType;

    @JsonProperty("post")
    private PostData post;

    public PostMessage() {
    }

    public PostMessage(String messageId, Instant timestamp, String eventType, PostData post) {
        this.messageId = messageId;
        this.timestamp = timestamp;
        this.eventType = eventType;
        this.post = post;
    }

    public static PostMessage fromPost(Post post) {
        AccountSnapshotData creatorData = new AccountSnapshotData(
                post.getCreator().getId().toHexString(),
                post.getCreator().getUsername(),
                post.getCreator().getEmail()
        );

        AccountSnapshotData boardOwnerData = new AccountSnapshotData(
                post.getBoard().getOwner().getId().toHexString(),
                post.getBoard().getOwner().getUsername(),
                post.getBoard().getOwner().getEmail()
        );

        BoardSnapshotData boardData = new BoardSnapshotData(
                post.getBoard().getId().toHexString(),
                post.getBoard().getName(),
                boardOwnerData
        );

        PostData postData = new PostData(
                post.getId().toHexString(),
                post.getContent(),
                creatorData,
                boardData,
                post.getCreatedAt(),
                post.getVersion()
        );

        return new PostMessage(
                UUID.randomUUID().toString(),
                Instant.now(),
                "POST_CREATED",
                postData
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

    public PostData getPost() {
        return post;
    }

    public void setPost(PostData post) {
        this.post = post;
    }

    public static class PostData {
        @JsonProperty("id")
        private String id;

        @JsonProperty("content")
        private String content;

        @JsonProperty("creator")
        private AccountSnapshotData creator;

        @JsonProperty("board")
        private BoardSnapshotData board;

        @JsonProperty("createdAt")
        private Instant createdAt;

        @JsonProperty("version")
        private int version;

        public PostData() {
        }

        public PostData(String id, String content, AccountSnapshotData creator,
                        BoardSnapshotData board, Instant createdAt, int version) {
            this.id = id;
            this.content = content;
            this.creator = creator;
            this.board = board;
            this.createdAt = createdAt;
            this.version = version;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getContent() {
            return content;
        }

        public void setContent(String content) {
            this.content = content;
        }

        public AccountSnapshotData getCreator() {
            return creator;
        }

        public void setCreator(AccountSnapshotData creator) {
            this.creator = creator;
        }

        public BoardSnapshotData getBoard() {
            return board;
        }

        public void setBoard(BoardSnapshotData board) {
            this.board = board;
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

    public static class BoardSnapshotData {
        @JsonProperty("id")
        private String id;

        @JsonProperty("name")
        private String name;

        @JsonProperty("owner")
        private AccountSnapshotData owner;

        public BoardSnapshotData() {
        }

        public BoardSnapshotData(String id, String name, AccountSnapshotData owner) {
            this.id = id;
            this.name = name;
            this.owner = owner;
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
