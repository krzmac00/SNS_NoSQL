package org.example.Mappers;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.Board;

import java.util.ArrayList;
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
        doc.append("name", board.getName())
           .append("version", board.getVersion())
           .append("memberIds", board.getMemberIds());
        return doc;
    }

    public static Board fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        Board board = new Board();
        board.setId(doc.getObjectId("_id"));
        board.setName(doc.getString("name"));
        board.setVersion(doc.getInteger("version", 0));
        List<ObjectId> memberIds = doc.getList("memberIds", ObjectId.class);
        board.setMemberIds(memberIds != null ? new ArrayList<>(memberIds) : new ArrayList<>());
        return board;
    }
}
