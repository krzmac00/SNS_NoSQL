package org.example.Mappers;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.Account;
import org.example.Entities.Admin;
import org.example.Entities.User;

import java.util.ArrayList;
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
        doc.append("email", account.getEmail())
           .append("password", account.getPassword())
           .append("accountType", account.getAccountType())
           .append("version", account.getVersion())
           .append("boardIds", account.getBoardIds());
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
        account.setVersion(doc.getInteger("version", 0));
        List<ObjectId> boardIds = doc.getList("boardIds", ObjectId.class);
        account.setBoardIds(boardIds != null ? new ArrayList<>(boardIds) : new ArrayList<>());
        return account;
    }
}
