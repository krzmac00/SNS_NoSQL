package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.Comment;

import java.util.Date;

public class CommentMapper {

    public static Document toDocument(Comment comment) {
        if (comment == null) {
            return null;
        }
        Document doc = new Document();
        doc.append("_id", comment.getId())
           .append("content", comment.getContent())
           .append("creator", AccountMapper.toDocumentShallow(comment.getCreator()))
           .append("createdAt", comment.getCreatedAt() != null ? Date.from(comment.getCreatedAt()) : null)
           .append("version", comment.getVersion());
        return doc;
    }

    public static Comment fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        Comment comment = new Comment();
        comment.setId(doc.getObjectId("_id"));
        comment.setContent(doc.getString("content"));
        comment.setCreator(AccountMapper.fromDocumentShallow(doc.get("creator", Document.class)));
        Date createdAtDate = doc.getDate("createdAt");
        comment.setCreatedAt(createdAtDate != null ? createdAtDate.toInstant() : null);
        comment.setVersion(doc.getInteger("version", 0));
        return comment;
    }
}
