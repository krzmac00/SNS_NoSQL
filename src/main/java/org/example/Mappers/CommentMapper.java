package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.Comment;
import org.example.Entities.Reaction;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class CommentMapper {

    public static Document toDocument(Comment comment) {
        if (comment == null) {
            return null;
        }
        Document doc = new Document();
        doc.append("_id", comment.getId())
           .append("content", comment.getContent())
           .append("creator", AccountSnapshotMapper.toDocument(comment.getCreator()))
           .append("createdAt", comment.getCreatedAt() != null ? Date.from(comment.getCreatedAt()) : null)
           .append("version", comment.getVersion());

        List<Document> reactionDocs = new ArrayList<>();
        for (Reaction reaction : comment.getReactions()) {
            reactionDocs.add(ReactionMapper.toDocument(reaction));
        }
        doc.append("reactions", reactionDocs);

        return doc;
    }

    public static Comment fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        Comment comment = new Comment();
        comment.setId(doc.getObjectId("_id"));
        comment.setContent(doc.getString("content"));
        comment.setCreator(AccountSnapshotMapper.fromDocument(doc.get("creator", Document.class)));
        Date createdAtDate = doc.getDate("createdAt");
        comment.setCreatedAt(createdAtDate != null ? createdAtDate.toInstant() : null);
        comment.setVersion(doc.getInteger("version", 0));

        List<Document> reactionDocs = doc.getList("reactions", Document.class);
        List<Reaction> reactions = new ArrayList<>();
        if (reactionDocs != null) {
            for (Document reactionDoc : reactionDocs) {
                reactions.add(ReactionMapper.fromDocument(reactionDoc));
            }
        }
        comment.clearAndAddAllReactions(reactions);

        return comment;
    }
}
