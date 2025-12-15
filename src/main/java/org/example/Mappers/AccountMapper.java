package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.Account;
import org.example.Entities.Admin;
import org.example.Entities.Board;
import org.example.Entities.User;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class AccountMapper {

    public static Document toDocument(Account account) {
        if (account == null) {
            return null;
        }
        Document doc = new Document();
        if (account.getId() != null) {
            doc.append("_id", account.getId());
        }
        List<Document> boardDocs = new ArrayList<>();
        for (Board board : account.getBoards()) {
            boardDocs.add(BoardMapper.toDocumentShallow(board));
        }
        doc.append("email", account.getEmail())
           .append("password", account.getPassword())
           .append("accountType", account.getAccountType())
           .append("createdAt", account.getCreatedAt() != null ? Date.from(account.getCreatedAt()) : null)
           .append("version", account.getVersion())
           .append("boards", boardDocs);
        return doc;
    }

    public static Document toDocumentShallow(Account account) {
        if (account == null) {
            return null;
        }
        Document doc = new Document();
        if (account.getId() != null) {
            doc.append("_id", account.getId());
        }
        doc.append("email", account.getEmail())
           .append("password", account.getPassword())
           .append("accountType", account.getAccountType())
           .append("createdAt", account.getCreatedAt() != null ? Date.from(account.getCreatedAt()) : null)
           .append("version", account.getVersion())
           .append("boards", new ArrayList<>());
        return doc;
    }

    public static Account fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        String accountType = doc.getString("accountType");
        Account account;
        if ("ADMIN".equals(accountType)) {
            account = new Admin();
        } else {
            account = new User();
        }
        account.setId(doc.getObjectId("_id"));
        account.setEmail(doc.getString("email"));
        account.setPassword(doc.getString("password"));
        Date createdAtDate = doc.getDate("createdAt");
        account.setCreatedAt(createdAtDate != null ? createdAtDate.toInstant() : null);
        account.setVersion(doc.getInteger("version", 0));

        List<Document> boardDocs = doc.getList("boards", Document.class);
        List<Board> boards = new ArrayList<>();
        if (boardDocs != null) {
            for (Document boardDoc : boardDocs) {
                boards.add(BoardMapper.fromDocumentShallow(boardDoc));
            }
        }
        account.clearAndAddAllBoards(boards);
        return account;
    }

    public static Account fromDocumentShallow(Document doc) {
        if (doc == null) {
            return null;
        }
        String accountType = doc.getString("accountType");
        Account account;
        if ("ADMIN".equals(accountType)) {
            account = new Admin();
        } else {
            account = new User();
        }
        account.setId(doc.getObjectId("_id"));
        account.setEmail(doc.getString("email"));
        account.setPassword(doc.getString("password"));
        Date createdAtDate = doc.getDate("createdAt");
        account.setCreatedAt(createdAtDate != null ? createdAtDate.toInstant() : null);
        account.setVersion(doc.getInteger("version", 0));
        return account;
    }
}
