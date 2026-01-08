package org.example.Repositories;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.Account;
import org.example.Entities.Board;
import org.example.Entities.Comment;
import org.example.Entities.Post;
import org.example.Mappers.CommentMapper;
import org.example.Mappers.PostMapper;
import org.example.Repositories.Interfaces.MongoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class MongoPostRepository implements MongoRepository<Post> {
    private static final Logger logger = LoggerFactory.getLogger(MongoPostRepository.class);
    private static final String COLLECTION_NAME = "posts";
    private final MongoCollection<Document> collection;

    public MongoPostRepository(MongoDatabase database) {
        this.collection = database.getCollection(COLLECTION_NAME);
    }

    @Override
    public void create(Post post) {
        Document doc = PostMapper.toDocument(post);
        collection.insertOne(doc);
        post.setId(doc.getObjectId("_id"));
        logger.info("Created post with id: {}", post.getId());
    }

    @Override
    public Post getById(ObjectId id) {
        Document doc = collection.find(Filters.eq("_id", id)).first();
        return PostMapper.fromDocument(doc);
    }

    @Override
    public List<Post> getAll() {
        List<Post> posts = new ArrayList<>();
        for (Document doc : collection.find()) {
            posts.add(PostMapper.fromDocument(doc));
        }
        return posts;
    }

    @Override
    public boolean update(Post post) {
        int currentVersion = post.getVersion();
        UpdateResult result = collection.updateOne(
                Filters.and(
                        Filters.eq("_id", post.getId()),
                        Filters.eq("version", currentVersion)
                ),
                Updates.combine(
                        Updates.set("content", post.getContent()),
                        Updates.inc("version", 1)
                )
        );

        if (result.getModifiedCount() == 0) {
            logger.warn("Failed to update post {}. Possible version conflict.", post.getId());
            return false;
        }

        post.setVersion(currentVersion + 1);
        logger.info("Updated post with id: {}", post.getId());
        return true;
    }

    @Override
    public boolean delete(ObjectId id) {
        DeleteResult result = collection.deleteOne(Filters.eq("_id", id));
        if (result.getDeletedCount() > 0) {
            logger.info("Deleted post with id: {}", id);
            return true;
        }
        return false;
    }

    public List<Post> getByBoard(Board board) {
        List<Post> posts = new ArrayList<>();
        for (Document doc : collection.find(Filters.eq("board._id", board.getId()))) {
            posts.add(PostMapper.fromDocument(doc));
        }
        return posts;
    }

    public List<Post> getByCreator(Account creator) {
        List<Post> posts = new ArrayList<>();
        for (Document doc : collection.find(Filters.eq("creator._id", creator.getId()))) {
            posts.add(PostMapper.fromDocument(doc));
        }
        return posts;
    }

    public boolean addComment(ObjectId postId, Comment comment) {
        UpdateResult result = collection.updateOne(
                Filters.eq("_id", postId),
                Updates.push("comments", CommentMapper.toDocument(comment))
        );

        if (result.getModifiedCount() > 0) {
            logger.info("Added comment {} to post {}", comment.getId(), postId);
            return true;
        }
        return false;
    }

    public boolean updateComment(ObjectId postId, ObjectId commentId, String content) {
        UpdateResult result = collection.updateOne(
                Filters.and(
                        Filters.eq("_id", postId),
                        Filters.eq("comments._id", commentId)
                ),
                Updates.combine(
                        Updates.set("comments.$.content", content),
                        Updates.inc("comments.$.version", 1)
                )
        );

        if (result.getModifiedCount() > 0) {
            logger.info("Updated comment {} in post {}", commentId, postId);
            return true;
        }
        return false;
    }

    public boolean deleteComment(ObjectId postId, ObjectId commentId) {
        UpdateResult result = collection.updateOne(
                Filters.eq("_id", postId),
                Updates.pull("comments", new Document("_id", commentId))
        );

        if (result.getModifiedCount() > 0) {
            logger.info("Deleted comment {} from post {}", commentId, postId);
            return true;
        }
        return false;
    }

    public boolean deleteByBoard(Board board) {
        DeleteResult result = collection.deleteMany(Filters.eq("board._id", board.getId()));
        logger.info("Deleted {} posts for board {}", result.getDeletedCount(), board.getId());
        return result.getDeletedCount() > 0;
    }

    public boolean deleteByCreator(Account creator) {
        DeleteResult result = collection.deleteMany(Filters.eq("creator._id", creator.getId()));
        logger.info("Deleted {} posts for creator {}", result.getDeletedCount(), creator.getId());
        return result.getDeletedCount() > 0;
    }

    public String getByIdAsJson(ObjectId id) {
        Document doc = collection.find(Filters.eq("_id", id)).first();
        return doc != null ? doc.toJson() : null;
    }
}
