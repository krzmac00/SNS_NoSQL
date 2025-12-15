package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.BoardMember;

import java.util.Date;

public class BoardMemberMapper {

    public static Document toDocument(BoardMember member) {
        if (member == null) {
            return null;
        }
        Document doc = new Document();
        doc.append("account", AccountSnapshotMapper.toDocument(member.getAccount()))
           .append("joinedAt", member.getJoinedAt() != null ? Date.from(member.getJoinedAt()) : null);
        return doc;
    }

    public static BoardMember fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        BoardMember member = new BoardMember();
        member.setAccount(AccountSnapshotMapper.fromDocument(doc.get("account", Document.class)));
        Date joinedAtDate = doc.getDate("joinedAt");
        member.setJoinedAt(joinedAtDate != null ? joinedAtDate.toInstant() : null);
        return member;
    }
}
