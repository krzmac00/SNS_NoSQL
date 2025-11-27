package org.example.Entities;

import org.bson.Document;
import org.bson.types.ObjectId;

public class Comment {
    private ObjectId id;
    private String content;
    private ObjectId creatorId;
    private int version;

    public Comment() {
        this.id = new ObjectId();
        this.version = 0;
    }

    public Comment(String content, ObjectId creatorId) {
        this.id = new ObjectId();
        this.content = content;
        this.creatorId = creatorId;
        this.version = 0;
    }

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public ObjectId getCreatorId() {
        return creatorId;
    }

    public void setCreatorId(ObjectId creatorId) {
        this.creatorId = creatorId;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public Document toDocument() {
        Document doc = new Document();
        doc.append("_id", id)
           .append("content", content)
           .append("creatorId", creatorId)
           .append("version", version);
        return doc;
    }

    public static Comment fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        Comment comment = new Comment();
        comment.setId(doc.getObjectId("_id"));
        comment.setContent(doc.getString("content"));
        comment.setCreatorId(doc.getObjectId("creatorId"));
        comment.setVersion(doc.getInteger("version", 0));
        return comment;
    }
}
