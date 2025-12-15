package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.Account;
import org.example.Entities.Board;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class BoardMapper {

    public static Document toDocument(Board board) {
        if (board == null) {
            return null;
        }
        Document doc = new Document();
        if (board.getId() != null) {
            doc.append("_id", board.getId());
        }
        List<Document> memberDocs = new ArrayList<>();
        for (Account member : board.getMembers()) {
            memberDocs.add(AccountMapper.toDocumentShallow(member));
        }
        doc.append("name", board.getName())
           .append("owner", AccountMapper.toDocumentShallow(board.getOwner()))
           .append("createdAt", board.getCreatedAt() != null ? Date.from(board.getCreatedAt()) : null)
           .append("version", board.getVersion())
           .append("members", memberDocs);
        return doc;
    }

    public static Document toDocumentShallow(Board board) {
        if (board == null) {
            return null;
        }
        Document doc = new Document();
        if (board.getId() != null) {
            doc.append("_id", board.getId());
        }
        doc.append("name", board.getName())
           .append("owner", AccountMapper.toDocumentShallow(board.getOwner()))
           .append("createdAt", board.getCreatedAt() != null ? Date.from(board.getCreatedAt()) : null)
           .append("version", board.getVersion())
           .append("members", new ArrayList<>());
        return doc;
    }

    public static Board fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        Board board = new Board();
        board.setId(doc.getObjectId("_id"));
        board.setName(doc.getString("name"));
        board.setOwner(AccountMapper.fromDocumentShallow(doc.get("owner", Document.class)));
        Date createdAtDate = doc.getDate("createdAt");
        board.setCreatedAt(createdAtDate != null ? createdAtDate.toInstant() : null);
        board.setVersion(doc.getInteger("version", 0));

        List<Document> memberDocs = doc.getList("members", Document.class);
        List<Account> members = new ArrayList<>();
        if (memberDocs != null) {
            for (Document memberDoc : memberDocs) {
                members.add(AccountMapper.fromDocumentShallow(memberDoc));
            }
        }
        board.clearAndAddAllMembers(members);
        return board;
    }

    public static Board fromDocumentShallow(Document doc) {
        if (doc == null) {
            return null;
        }
        Board board = new Board();
        board.setId(doc.getObjectId("_id"));
        board.setName(doc.getString("name"));
        board.setOwner(AccountMapper.fromDocumentShallow(doc.get("owner", Document.class)));
        Date createdAtDate = doc.getDate("createdAt");
        board.setCreatedAt(createdAtDate != null ? createdAtDate.toInstant() : null);
        board.setVersion(doc.getInteger("version", 0));
        return board;
    }
}
