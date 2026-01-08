package org.example.Repositories;

import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Updates;
import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.Account;
import org.example.Mappers.AccountMapper;
import org.example.Repositories.Interfaces.MongoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class MongoAccountRepository implements MongoRepository<Account> {
    private static final Logger logger = LoggerFactory.getLogger(MongoAccountRepository.class);
    private static final String COLLECTION_NAME = "accounts";
    private final MongoCollection<Document> collection;

    public MongoAccountRepository(MongoDatabase database) {
        this.collection = database.getCollection(COLLECTION_NAME);
    }

    @Override
    public void create(Account account) {
        try {
            Document doc = AccountMapper.toDocument(account);
            collection.insertOne(doc);
            account.setId(doc.getObjectId("_id"));
            logger.info("Created account with id: {}", account.getId());
        } catch (MongoWriteException e) {
            if (e.getError().getCode() == 11000) {
                throw new IllegalArgumentException("Account with this email already exists");
            }
            throw e;
        }
    }

    @Override
    public Account getById(ObjectId id) {
        Document doc = collection.find(Filters.eq("_id", id)).first();
        return AccountMapper.fromDocument(doc);
    }

    public Account getByEmail(String email) {
        Document doc = collection.find(Filters.eq("email", email)).first();
        return AccountMapper.fromDocument(doc);
    }

    public Account getByUsername(String username) {
        Document doc = collection.find(Filters.eq("username", username)).first();
        return AccountMapper.fromDocument(doc);
    }

    @Override
    public List<Account> getAll() {
        List<Account> accounts = new ArrayList<>();
        for (Document doc : collection.find()) {
            accounts.add(AccountMapper.fromDocument(doc));
        }
        return accounts;
    }

    @Override
    public boolean update(Account account) {
        int currentVersion = account.getVersion();
        UpdateResult result = collection.updateOne(
                Filters.and(
                        Filters.eq("_id", account.getId()),
                        Filters.eq("version", currentVersion)
                ),
                Updates.combine(
                        Updates.set("username", account.getUsername()),
                        Updates.set("email", account.getEmail()),
                        Updates.set("password", account.getPassword()),
                        Updates.set("boardIds", account.getBoardIds()),
                        Updates.set("postIds", account.getPostIds()),
                        Updates.set("commentIds", account.getCommentIds()),
                        Updates.inc("version", 1)
                )
        );

        if (result.getModifiedCount() == 0) {
            logger.warn("Failed to update account {}. Possible version conflict.", account.getId());
            return false;
        }

        account.setVersion(currentVersion + 1);
        logger.info("Updated account with id: {}", account.getId());
        return true;
    }

    @Override
    public boolean delete(ObjectId id) {
        DeleteResult result = collection.deleteOne(Filters.eq("_id", id));
        if (result.getDeletedCount() > 0) {
            logger.info("Deleted account with id: {}", id);
            return true;
        }
        return false;
    }

    public boolean addBoardIdToAccount(ObjectId accountId, ObjectId boardId) {
        UpdateResult result = collection.updateOne(
                Filters.and(
                        Filters.eq("_id", accountId),
                        Filters.not(Filters.eq("boardIds", boardId))
                ),
                Updates.push("boardIds", boardId)
        );
        return result.getModifiedCount() > 0;
    }

    public boolean removeBoardIdFromAccount(ObjectId accountId, ObjectId boardId) {
        UpdateResult result = collection.updateOne(
                Filters.eq("_id", accountId),
                Updates.pull("boardIds", boardId)
        );
        return result.getModifiedCount() > 0;
    }

    public boolean addPostIdToAccount(ObjectId accountId, ObjectId postId) {
        UpdateResult result = collection.updateOne(
                Filters.and(
                        Filters.eq("_id", accountId),
                        Filters.not(Filters.eq("postIds", postId))
                ),
                Updates.push("postIds", postId)
        );
        return result.getModifiedCount() > 0;
    }

    public boolean removePostIdFromAccount(ObjectId accountId, ObjectId postId) {
        UpdateResult result = collection.updateOne(
                Filters.eq("_id", accountId),
                Updates.pull("postIds", postId)
        );
        return result.getModifiedCount() > 0;
    }

    public boolean addCommentIdToAccount(ObjectId accountId, ObjectId commentId) {
        UpdateResult result = collection.updateOne(
                Filters.and(
                        Filters.eq("_id", accountId),
                        Filters.not(Filters.eq("commentIds", commentId))
                ),
                Updates.push("commentIds", commentId)
        );
        return result.getModifiedCount() > 0;
    }

    public boolean removeCommentIdFromAccount(ObjectId accountId, ObjectId commentId) {
        UpdateResult result = collection.updateOne(
                Filters.eq("_id", accountId),
                Updates.pull("commentIds", commentId)
        );
        return result.getModifiedCount() > 0;
    }

    public String getByIdAsJson(ObjectId id) {
        Document doc = collection.find(Filters.eq("_id", id)).first();
        return doc != null ? doc.toJson() : null;
    }
}
