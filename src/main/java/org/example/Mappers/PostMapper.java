package org.example.Mappers;

import org.bson.Document;
import org.example.Entities.Comment;
import org.example.Entities.Post;

import java.util.ArrayList;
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
           .append("creatorId", post.getCreatorId())
           .append("boardId", post.getBoardId())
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
        post.setCreatorId(doc.getObjectId("creatorId"));
        post.setBoardId(doc.getObjectId("boardId"));
        post.setVersion(doc.getInteger("version", 0));

        List<Document> commentDocs = doc.getList("comments", Document.class);
        List<Comment> comments = new ArrayList<>();
        if (commentDocs != null) {
            for (Document commentDoc : commentDocs) {
                comments.add(CommentMapper.fromDocument(commentDoc));
            }
        }
        post.setComments(comments);
        return post;
    }
}
