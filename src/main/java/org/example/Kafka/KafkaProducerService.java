package org.example.Kafka;

import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.example.Entities.Board;
import org.example.Entities.Post;
import org.example.Kafka.Messages.BoardMessage;
import org.example.Kafka.Messages.PostMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.ExecutionException;

public class KafkaProducerService implements AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(KafkaProducerService.class);
    private final KafkaProducer<String, String> producer;
    private final String boardsTopic;
    private final String postsTopic;

    public KafkaProducerService() {
        Properties config = loadConfiguration();
        this.producer = new KafkaProducer<>(config);
        this.boardsTopic = config.getProperty("topic.boards", "boards");
        this.postsTopic = config.getProperty("topic.posts", "posts");
        logger.info("Kafka producer initialized with bootstrap servers: {}",
                config.getProperty("bootstrap.servers"));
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
        BoardMessage message = BoardMessage.fromBoard(board);
        String json = message.toJson();
        String key = board.getId().toHexString();

        ProducerRecord<String, String> record = new ProducerRecord<>(boardsTopic, key, json);

        try {
            RecordMetadata metadata = producer.send(record).get();
            logger.info("Sent board message to Kafka - Topic: {}, Partition: {}, Offset: {}, Key: {}",
                    metadata.topic(), metadata.partition(), metadata.offset(), key);
        } catch (InterruptedException | ExecutionException e) {
            logger.error("Failed to send board message to Kafka: {}", e.getMessage());
            throw new Exception("Failed to send board message to Kafka", e);
        }
    }

    public void sendPostCreated(Post post) throws Exception {
        PostMessage message = PostMessage.fromPost(post);
        String json = message.toJson();
        String key = post.getId().toHexString();

        ProducerRecord<String, String> record = new ProducerRecord<>(postsTopic, key, json);

        try {
            RecordMetadata metadata = producer.send(record).get();
            logger.info("Sent post message to Kafka - Topic: {}, Partition: {}, Offset: {}, Key: {}",
                    metadata.topic(), metadata.partition(), metadata.offset(), key);
        } catch (InterruptedException | ExecutionException e) {
            logger.error("Failed to send post message to Kafka: {}", e.getMessage());
            throw new Exception("Failed to send post message to Kafka", e);
        }
    }

    @Override
    public void close() {
        if (producer != null) {
            logger.info("Closing Kafka producer...");
            producer.close();
            logger.info("Kafka producer closed successfully");
        }
    }
}
