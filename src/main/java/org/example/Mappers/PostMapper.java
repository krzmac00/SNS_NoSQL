package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.Comment;
import org.example.Entities.Post;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class PostMapper {

    public static Document toDocument(Post post) {
        if (post == null) {
            return null;
        }
        Document doc = new Document();
        if (post.getId() != null) {
            doc.append("_id", post.getId());
        }
        List<Document> commentDocs = new ArrayList<>();
        for (Comment comment : post.getComments()) {
            commentDocs.add(CommentMapper.toDocument(comment));
        }
        doc.append("content", post.getContent())
           .append("creator", AccountMapper.toDocumentShallow(post.getCreator()))
           .append("board", BoardMapper.toDocumentShallow(post.getBoard()))
           .append("createdAt", post.getCreatedAt() != null ? Date.from(post.getCreatedAt()) : null)
           .append("version", post.getVersion())
           .append("comments", commentDocs);
        return doc;
    }

    public static Post fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        Post post = new Post();
        post.setId(doc.getObjectId("_id"));
        post.setContent(doc.getString("content"));
        post.setCreator(AccountMapper.fromDocumentShallow(doc.get("creator", Document.class)));
        post.setBoard(BoardMapper.fromDocumentShallow(doc.get("board", Document.class)));
        Date createdAtDate = doc.getDate("createdAt");
        post.setCreatedAt(createdAtDate != null ? createdAtDate.toInstant() : null);
        post.setVersion(doc.getInteger("version", 0));

        List<Document> commentDocs = doc.getList("comments", Document.class);
        List<Comment> comments = new ArrayList<>();
        if (commentDocs != null) {
            for (Document commentDoc : commentDocs) {
                comments.add(CommentMapper.fromDocument(commentDoc));
            }
        }
        post.clearAndAddAllComments(comments);
        return post;
    }
}
