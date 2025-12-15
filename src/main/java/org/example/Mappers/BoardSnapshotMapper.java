package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.BoardSnapshot;

public class BoardSnapshotMapper {

    public static Document toDocument(BoardSnapshot snapshot) {
        if (snapshot == null) {
            return null;
        }
        Document doc = new Document();
        if (snapshot.getId() != null) {
            doc.append("_id", snapshot.getId());
        }
        doc.append("name", snapshot.getName())
           .append("owner", AccountSnapshotMapper.toDocument(snapshot.getOwner()));
        return doc;
    }

    public static BoardSnapshot fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        BoardSnapshot snapshot = new BoardSnapshot();
        snapshot.setId(doc.getObjectId("_id"));
        snapshot.setName(doc.getString("name"));
        snapshot.setOwner(AccountSnapshotMapper.fromDocument(doc.get("owner", Document.class)));
        return snapshot;
    }
}
