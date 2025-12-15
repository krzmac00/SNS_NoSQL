package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.Board;
import org.example.Entities.BoardMember;
import org.example.Entities.Post;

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
        for (BoardMember member : board.getMembers()) {
            memberDocs.add(BoardMemberMapper.toDocument(member));
        }
        List<Document> postDocs = new ArrayList<>();
        for (Post post : board.getPosts()) {
            postDocs.add(PostMapper.toDocument(post));
        }
        doc.append("name", board.getName())
           .append("owner", AccountSnapshotMapper.toDocument(board.getOwner()))
           .append("createdAt", board.getCreatedAt() != null ? Date.from(board.getCreatedAt()) : null)
           .append("version", board.getVersion())
           .append("members", memberDocs)
           .append("posts", postDocs);
        return doc;
    }

    public static Board fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        Board board = new Board();
        board.setId(doc.getObjectId("_id"));
        board.setName(doc.getString("name"));
        board.setOwner(AccountSnapshotMapper.fromDocument(doc.get("owner", Document.class)));
        Date createdAtDate = doc.getDate("createdAt");
        board.setCreatedAt(createdAtDate != null ? createdAtDate.toInstant() : null);
        board.setVersion(doc.getInteger("version", 0));

        List<Document> memberDocs = doc.getList("members", Document.class);
        List<BoardMember> members = new ArrayList<>();
        if (memberDocs != null) {
            for (Document memberDoc : memberDocs) {
                members.add(BoardMemberMapper.fromDocument(memberDoc));
            }
        }
        board.clearAndAddAllMembers(members);

        List<Document> postDocs = doc.getList("posts", Document.class);
        List<Post> posts = new ArrayList<>();
        if (postDocs != null) {
            for (Document postDoc : postDocs) {
                posts.add(PostMapper.fromDocument(postDoc));
            }
        }
        board.clearAndAddAllPosts(posts);

        return board;
    }
}
