package org.example.Repositories;

import com.mongodb.MongoWriteException;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.ConsumedMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;

public class MongoConsumedMessageRepository {
    private static final Logger logger = LoggerFactory.getLogger(MongoConsumedMessageRepository.class);
    private final MongoCollection<Document> collection;

    public MongoConsumedMessageRepository(MongoDatabase database) {
        this.collection = database.getCollection("consumer");
        createIndexes();
    }

    private void createIndexes() {
        try {
            collection.createIndex(Indexes.ascending("messageId"),
                    new IndexOptions().unique(true));
            collection.createIndex(Indexes.compoundIndex(
                    Indexes.ascending("topic"),
                    Indexes.ascending("partition"),
                    Indexes.ascending("offset")
            ));
            logger.info("Created indexes for consumer collection");
        } catch (Exception e) {
            logger.warn("Indexes may already exist: {}", e.getMessage());
        }
    }

    public boolean save(ConsumedMessage message) {
        try {
            Document doc = new Document()
                    .append("messageId", message.getMessageId())
                    .append("topic", message.getTopic())
                    .append("partition", message.getPartition())
                    .append("offset", message.getOffset())
                    .append("key", message.getKey())
                    .append("value", message.getValue())
                    .append("consumedAt", message.getConsumedAt().toString())
                    .append("consumerGroupId", message.getConsumerGroupId());

            collection.insertOne(doc);
            message.setId(doc.getObjectId("_id"));
            return true;
        } catch (MongoWriteException e) {
            if (e.getError().getCode() == 11000) {
                logger.warn("Duplicate message detected (messageId: {}). Skipping.",
                        message.getMessageId());
                return false;
            }
            throw e;
        }
    }

    public boolean exists(String messageId) {
        Document query = new Document("messageId", messageId);
        return collection.find(query).first() != null;
    }

    public long count() {
        return collection.countDocuments();
    }

    public long countByTopic(String topic) {
        Document query = new Document("topic", topic);
        return collection.countDocuments(query);
    }
}
