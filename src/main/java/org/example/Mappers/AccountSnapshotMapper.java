package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.AccountSnapshot;

public class AccountSnapshotMapper {

    public static Document toDocument(AccountSnapshot snapshot) {
        if (snapshot == null) {
            return null;
        }
        Document doc = new Document();
        if (snapshot.getId() != null) {
            doc.append("_id", snapshot.getId());
        }
        doc.append("username", snapshot.getUsername())
           .append("email", snapshot.getEmail());
        return doc;
    }

    public static AccountSnapshot fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        AccountSnapshot snapshot = new AccountSnapshot();
        snapshot.setId(doc.getObjectId("_id"));
        snapshot.setUsername(doc.getString("username"));
        snapshot.setEmail(doc.getString("email"));
        return snapshot;
    }
}
