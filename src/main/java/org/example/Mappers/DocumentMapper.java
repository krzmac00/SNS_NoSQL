package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.*;

public class DocumentMapper {

    public static Document accountToDocument(Account account) {
        return AccountMapper.toDocument(account);
    }

    public static Account documentToAccount(Document doc) {
        return AccountMapper.fromDocument(doc);
    }

    public static Document boardToDocument(Board board) {
        return BoardMapper.toDocument(board);
    }

    public static Board documentToBoard(Document doc) {
        return BoardMapper.fromDocument(doc);
    }

    public static Document postToDocument(Post post) {
        return PostMapper.toDocument(post);
    }

    public static Post documentToPost(Document doc) {
        return PostMapper.fromDocument(doc);
    }

    public static Document commentToDocument(Comment comment) {
        return CommentMapper.toDocument(comment);
    }

    public static Comment documentToComment(Document doc) {
        return CommentMapper.fromDocument(doc);
    }
}
