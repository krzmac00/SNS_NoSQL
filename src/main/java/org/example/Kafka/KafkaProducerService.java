package org.example.Kafka;

import org.apache.avro.specific.SpecificRecord;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.example.Entities.Board;
import org.example.Entities.Post;
import org.example.kafka.events.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

public class KafkaProducerService implements AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(KafkaProducerService.class);
    private final KafkaProducer<String, SpecificRecord> producer;
    private final String boardsTopic;
    private final String postsTopic;

    public KafkaProducerService() {
        Properties config = loadConfiguration();
        this.producer = new KafkaProducer<>(config);
        this.boardsTopic = config.getProperty("topic.boards", "boards");
        this.postsTopic = config.getProperty("topic.posts", "posts");
    }

    private Properties loadConfiguration() {
        Properties props = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("kafka.properties")) {
            if (input == null) {
                throw new RuntimeException("Unable to find kafka.properties");
            }
            props.load(input);

            Properties producerProps = new Properties();
            producerProps.put("bootstrap.servers", props.getProperty("bootstrap.servers"));
            producerProps.put("schema.registry.url", props.getProperty("schema.registry.url"));
            producerProps.put("acks", props.getProperty("producer.acks"));
            producerProps.put("retries", props.getProperty("producer.retries"));
            producerProps.put("enable.idempotence", props.getProperty("producer.enable.idempotence"));
            producerProps.put("max.in.flight.requests.per.connection",
                    props.getProperty("producer.max.in.flight.requests.per.connection"));
            producerProps.put("compression.type", props.getProperty("producer.compression.type"));
            producerProps.put("key.serializer", props.getProperty("producer.key.serializer"));
            producerProps.put("value.serializer", props.getProperty("producer.value.serializer"));

            producerProps.put("topic.boards", props.getProperty("topic.boards"));
            producerProps.put("topic.posts", props.getProperty("topic.posts"));

            return producerProps;
        } catch (IOException e) {
            throw new RuntimeException("Failed to load Kafka configuration", e);
        }
    }

    public void sendBoardCreated(Board board) throws Exception {
        AccountSnapshot ownerSnapshot = AccountSnapshot.newBuilder()
                .setId(board.getOwner().getId().toHexString())
                .setUsername(board.getOwner().getUsername())
                .setEmail(board.getOwner().getEmail())
                .build();

        org.example.kafka.events.Board avroBoard = org.example.kafka.events.Board.newBuilder()
                .setId(board.getId().toHexString())
                .setName(board.getName())
                .setOwner(ownerSnapshot)
                .setCreatedAt(board.getCreatedAt())
                .setVersion(board.getVersion())
                .build();

        BoardCreated event = BoardCreated.newBuilder()
                .setMessageId(UUID.randomUUID().toString())
                .setTimestamp(java.time.Instant.ofEpochMilli(System.currentTimeMillis()))
                .setEventType("BOARD_CREATED")
                .setBoard(avroBoard)
                .build();

        String key = board.getId().toHexString();
        ProducerRecord<String, SpecificRecord> record = new ProducerRecord<>(boardsTopic, key, event);

        try {
            RecordMetadata metadata = producer.send(record).get();
            logger.info("Sent board Avro message to Kafka - Topic: {}, Partition: {}, Offset: {}, Key: {}, Schema: {}",
                    metadata.topic(), metadata.partition(), metadata.offset(), key, event.getSchema().getName());
        } catch (InterruptedException | ExecutionException e) {
            logger.error("Failed to send board Avro message to Kafka: {}", e.getMessage());
            throw new Exception("Failed to send board Avro message to Kafka", e);
        }
    }

    public void sendCreatedPost(Post post) throws Exception {
        PostAccountSnapshot creatorSnapshot = PostAccountSnapshot.newBuilder()
                .setId(post.getCreator().getId().toHexString())
                .setUsername(post.getCreator().getUsername())
                .setEmail(post.getCreator().getEmail())
                .build();

        PostBoardOwnerSnapshot boardOwnerSnapshot = PostBoardOwnerSnapshot.newBuilder()
                .setId(post.getBoard().getOwner().getId().toHexString())
                .setUsername(post.getBoard().getOwner().getUsername())
                .setEmail(post.getBoard().getOwner().getEmail())
                .build();

        PostBoardSnapshot boardSnapshot = PostBoardSnapshot.newBuilder()
                .setId(post.getBoard().getId().toHexString())
                .setName(post.getBoard().getName())
                .setOwner(boardOwnerSnapshot)
                .build();

        PostData postData = PostData.newBuilder()
                .setId(post.getId().toHexString())
                .setContent(post.getContent())
                .setCreator(creatorSnapshot)
                .setBoard(boardSnapshot)
                .setCreatedAt(post.getCreatedAt())
                .setVersion(post.getVersion())
                .build();

        PostCreated event = PostCreated.newBuilder()
                .setMessageId(UUID.randomUUID().toString())
                .setTimestamp(java.time.Instant.ofEpochMilli(System.currentTimeMillis()))
                .setEventType("POST_CREATED")
                .setPost(postData)
                .build();

        String key = post.getId().toHexString();
        ProducerRecord<String, SpecificRecord> record = new ProducerRecord<>(postsTopic, key, event);

        try {
            RecordMetadata metadata = producer.send(record).get();
            logger.info("Sent post Avro message to Kafka - Topic: {}, Partition: {}, Offset: {}, Key: {}, Schema: {}",
                    metadata.topic(), metadata.partition(), metadata.offset(), key, event.getSchema().getName());
        } catch (InterruptedException | ExecutionException e) {
            logger.error("Failed to send post Avro message to Kafka: {}", e.getMessage());
            throw new Exception("Failed to send post Avro message to Kafka", e);
        }
    }

    @Override
    public void close() {
        if (producer != null) {
            producer.close();
        }
    }
}
