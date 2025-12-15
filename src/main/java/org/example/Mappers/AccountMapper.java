package org.example.Mappers;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.Account;
import org.example.Entities.Admin;
import org.example.Entities.User;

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
        doc.append("username", account.getUsername())
           .append("email", account.getEmail())
           .append("password", account.getPassword())
           .append("accountType", account.getAccountType())
           .append("createdAt", account.getCreatedAt() != null ? Date.from(account.getCreatedAt()) : null)
           .append("version", account.getVersion())
           .append("boardIds", account.getBoardIds())
           .append("postIds", account.getPostIds())
           .append("commentIds", account.getCommentIds());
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
        account.setUsername(doc.getString("username"));
        account.setEmail(doc.getString("email"));
        account.setPassword(doc.getString("password"));
        Date createdAtDate = doc.getDate("createdAt");
        account.setCreatedAt(createdAtDate != null ? createdAtDate.toInstant() : null);
        account.setVersion(doc.getInteger("version", 0));

        List<ObjectId> boardIds = doc.getList("boardIds", ObjectId.class);
        account.clearAndAddAllBoardIds(boardIds != null ? boardIds : new ArrayList<>());

        List<ObjectId> postIds = doc.getList("postIds", ObjectId.class);
        account.clearAndAddAllPostIds(postIds != null ? postIds : new ArrayList<>());

        List<ObjectId> commentIds = doc.getList("commentIds", ObjectId.class);
        account.clearAndAddAllCommentIds(commentIds != null ? commentIds : new ArrayList<>());

        return account;
    }
}
