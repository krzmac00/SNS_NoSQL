package org.example.Repositories;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.Board;
import org.example.Entities.BoardMember;
import org.example.Entities.Post;
import org.example.Mappers.AccountSnapshotMapper;
import org.example.Mappers.BoardMapper;
import org.example.Mappers.BoardMemberMapper;
import org.example.Mappers.PostMapper;
import org.example.Repositories.Interfaces.MongoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class MongoBoardRepository implements MongoRepository<Board> {
    private static final Logger logger = LoggerFactory.getLogger(MongoBoardRepository.class);
    private static final String COLLECTION_NAME = "boards";
    private final MongoCollection<Document> collection;

    public MongoBoardRepository(MongoDatabase database) {
        this.collection = database.getCollection(COLLECTION_NAME);
    }

    @Override
    public void create(Board board) {
        Document doc = BoardMapper.toDocument(board);
        collection.insertOne(doc);
        board.setId(doc.getObjectId("_id"));
        logger.info("Created board with id: {}", board.getId());
    }

    @Override
    public Board getById(ObjectId id) {
        Document doc = collection.find(Filters.eq("_id", id)).first();
        return BoardMapper.fromDocument(doc);
    }

    @Override
    public List<Board> getAll() {
        List<Board> boards = new ArrayList<>();
        for (Document doc : collection.find()) {
            boards.add(BoardMapper.fromDocument(doc));
        }
        return boards;
    }

    @Override
    public boolean update(Board board) {
        int currentVersion = board.getVersion();
        List<Document> memberDocs = new ArrayList<>();
        for (BoardMember member : board.getMembers()) {
            memberDocs.add(BoardMemberMapper.toDocument(member));
        }
        List<Document> postDocs = new ArrayList<>();
        for (Post post : board.getPosts()) {
            postDocs.add(PostMapper.toDocument(post));
        }
        UpdateResult result = collection.updateOne(
                Filters.and(
                        Filters.eq("_id", board.getId()),
                        Filters.eq("version", currentVersion)
                ),
                Updates.combine(
                        Updates.set("name", board.getName()),
                        Updates.set("owner", AccountSnapshotMapper.toDocument(board.getOwner())),
                        Updates.set("members", memberDocs),
                        Updates.set("posts", postDocs),
                        Updates.inc("version", 1)
                )
        );

        if (result.getModifiedCount() == 0) {
            logger.warn("Failed to update board {}. Possible version conflict.", board.getId());
            return false;
        }

        board.setVersion(currentVersion + 1);
        logger.info("Updated board with id: {}", board.getId());
        return true;
    }

    @Override
    public boolean delete(ObjectId id) {
        DeleteResult result = collection.deleteOne(Filters.eq("_id", id));
        if (result.getDeletedCount() > 0) {
            logger.info("Deleted board with id: {}", id);
            return true;
        }
        return false;
    }

    public boolean addMember(ObjectId boardId, BoardMember member) {
        UpdateResult result = collection.updateOne(
                Filters.and(
                        Filters.eq("_id", boardId),
                        Filters.not(Filters.elemMatch("members", Filters.eq("account._id", member.getAccount().getId())))
                ),
                Updates.push("members", BoardMemberMapper.toDocument(member))
        );
        return result.getModifiedCount() > 0;
    }

    public boolean removeMember(ObjectId boardId, ObjectId accountId) {
        UpdateResult result = collection.updateOne(
                Filters.eq("_id", boardId),
                Updates.pull("members", new Document("account._id", accountId))
        );
        return result.getModifiedCount() > 0;
    }

    public boolean addPost(ObjectId boardId, Post post) {
        UpdateResult result = collection.updateOne(
                Filters.eq("_id", boardId),
                Updates.push("posts", PostMapper.toDocument(post))
        );
        return result.getModifiedCount() > 0;
    }

    public boolean removePost(ObjectId boardId, ObjectId postId) {
        UpdateResult result = collection.updateOne(
                Filters.eq("_id", boardId),
                Updates.pull("posts", new Document("_id", postId))
        );
        return result.getModifiedCount() > 0;
    }

    public List<Board> getBoardsByMember(ObjectId accountId) {
        List<Board> boards = new ArrayList<>();
        for (Document doc : collection.find(Filters.elemMatch("members", Filters.eq("account._id", accountId)))) {
            boards.add(BoardMapper.fromDocument(doc));
        }
        return boards;
    }

    public List<Board> getBoardsByOwner(ObjectId ownerId) {
        List<Board> boards = new ArrayList<>();
        for (Document doc : collection.find(Filters.eq("owner._id", ownerId))) {
            boards.add(BoardMapper.fromDocument(doc));
        }
        return boards;
    }

    public String getByIdAsJson(ObjectId id) {
        Document doc = collection.find(Filters.eq("_id", id)).first();
        return doc != null ? doc.toJson() : null;
    }
}
