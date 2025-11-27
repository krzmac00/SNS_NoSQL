package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.Comment;

public class CommentMapper {

    public static Document toDocument(Comment comment) {
        if (comment == null) {
            return null;
        }
        Document doc = new Document();
        doc.append("_id", comment.getId())
           .append("content", comment.getContent())
           .append("creatorId", comment.getCreatorId())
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
        comment.setCreatorId(doc.getObjectId("creatorId"));
        comment.setVersion(doc.getInteger("version", 0));
        return comment;
    }
}
