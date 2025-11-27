package org.example.Entities;

import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.List;

public class Post {
    private ObjectId id;
    private String content;
    private ObjectId creatorId;
    private ObjectId boardId;
    private int version;
    private List<Comment> comments;

    public Post() {
        this.comments = new ArrayList<>();
        this.version = 0;
    }

    public Post(String content, ObjectId creatorId, ObjectId boardId) {
        this.content = content;
        this.creatorId = creatorId;
        this.boardId = boardId;
        this.comments = new ArrayList<>();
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

    public ObjectId getBoardId() {
        return boardId;
    }

    public void setBoardId(ObjectId boardId) {
        this.boardId = boardId;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public List<Comment> getComments() {
        return comments;
    }

    public void setComments(List<Comment> comments) {
        this.comments = comments;
    }

    public void addComment(Comment comment) {
        this.comments.add(comment);
    }

    public void removeComment(ObjectId commentId) {
        this.comments.removeIf(c -> c.getId().equals(commentId));
    }

    public Document toDocument() {
        Document doc = new Document();
        if (id != null) {
            doc.append("_id", id);
        }
        List<Document> commentDocs = new ArrayList<>();
        for (Comment comment : comments) {
            commentDocs.add(comment.toDocument());
        }
        doc.append("content", content)
           .append("creatorId", creatorId)
           .append("boardId", boardId)
           .append("version", version)
           .append("comments", commentDocs);
        return doc;
    }

    public static Post fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        Post post = new Post();
        post.setId(doc.getObjectId("_id"));
        post.setContent(doc.getString("content"));
        post.setCreatorId(doc.getObjectId("creatorId"));
        post.setBoardId(doc.getObjectId("boardId"));
        post.setVersion(doc.getInteger("version", 0));

        List<Document> commentDocs = doc.getList("comments", Document.class);
        List<Comment> comments = new ArrayList<>();
        if (commentDocs != null) {
            for (Document commentDoc : commentDocs) {
                comments.add(Comment.fromDocument(commentDoc));
            }
        }
        post.setComments(comments);
        return post;
    }
}
