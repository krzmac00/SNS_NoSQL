package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.Reaction;
import org.example.Entities.ReactionType;

import java.util.Date;

public class ReactionMapper {

    public static Document toDocument(Reaction reaction) {
        if (reaction == null) {
            return null;
        }
        Document doc = new Document();
        doc.append("account", AccountSnapshotMapper.toDocument(reaction.getAccount()))
           .append("leftAt", reaction.getLeftAt() != null ? Date.from(reaction.getLeftAt()) : null)
           .append("reactionType", reaction.getReactionType() != null ? reaction.getReactionType().name() : null);
        return doc;
    }

    public static Reaction fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        Reaction reaction = new Reaction();
        reaction.setAccount(AccountSnapshotMapper.fromDocument(doc.get("account", Document.class)));
        Date leftAtDate = doc.getDate("leftAt");
        reaction.setLeftAt(leftAtDate != null ? leftAtDate.toInstant() : null);
        String reactionTypeStr = doc.getString("reactionType");
        reaction.setReactionType(reactionTypeStr != null ? ReactionType.valueOf(reactionTypeStr) : null);
        return reaction;
    }
}
