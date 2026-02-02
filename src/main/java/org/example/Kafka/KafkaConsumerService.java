package org.example.Kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.example.Entities.ConsumedMessage;
import org.example.Repositories.MongoConsumedMessageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

public class KafkaConsumerService implements Runnable, AutoCloseable {
    private static final Logger logger = LoggerFactory.getLogger(KafkaConsumerService.class);
    private final KafkaConsumer<String, String> consumer;
    private final MongoConsumedMessageRepository repository;
    private final String consumerId;
    private final String consumerGroupId;
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final ObjectMapper objectMapper = new ObjectMapper();

    public KafkaConsumerService(String consumerId, MongoConsumedMessageRepository repository) {
        this.consumerId = consumerId;
        this.repository = repository;
        Properties config = loadConfiguration();
        this.consumer = new KafkaConsumer<>(config);
        this.consumerGroupId = config.getProperty("group.id");

        String boardsTopic = config.getProperty("topic.boards", "boards");
        String postsTopic = config.getProperty("topic.posts", "posts");
        consumer.subscribe(Arrays.asList(boardsTopic, postsTopic));

        logger.info("[{}] Kafka consumer initialized and subscribed to topics: {}, {}",
                consumerId, boardsTopic, postsTopic);
    }

    private Properties loadConfiguration() {
        Properties props = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("kafka.properties")) {
            if (input == null) {
                throw new RuntimeException("Unable to find kafka.properties");
            }
            props.load(input);

            Properties consumerProps = new Properties();
            consumerProps.put("bootstrap.servers", props.getProperty("bootstrap.servers"));
            consumerProps.put("group.id", props.getProperty("consumer.group.id"));
            consumerProps.put("auto.offset.reset", props.getProperty("consumer.auto.offset.reset"));
            consumerProps.put("enable.auto.commit", props.getProperty("consumer.enable.auto.commit"));
            consumerProps.put("isolation.level", props.getProperty("consumer.isolation.level"));
            consumerProps.put("key.deserializer", props.getProperty("consumer.key.deserializer"));
            consumerProps.put("value.deserializer", props.getProperty("consumer.value.deserializer"));
            consumerProps.put("max.poll.records", props.getProperty("consumer.max.poll.records"));
            consumerProps.put("client.id", consumerId);

            consumerProps.put("topic.boards", props.getProperty("topic.boards"));
            consumerProps.put("topic.posts", props.getProperty("topic.posts"));

            return consumerProps;
        } catch (IOException e) {
            throw new RuntimeException("Failed to load Kafka configuration", e);
        }
    }

    @Override
    public void run() {
        logger.info("[{}] Starting consumer loop...", consumerId);

        try {
            while (running.get()) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofSeconds(1));

                if (!records.isEmpty()) {
                    logger.info("[{}] Currently assigned partitions: {}",
                            consumerId, consumer.assignment());
                }

                for (ConsumerRecord<String, String> record : records) {
                    processRecord(record);
                }

                if (!records.isEmpty()) {
                    consumer.commitSync();
                    logger.debug("[{}] Committed offsets for {} records", consumerId, records.count());
                }
            }
        } catch (Exception e) {
            logger.error("[{}] Error in consumer loop: {}", consumerId, e.getMessage(), e);
        } finally {
            close();
        }
    }

    private void processRecord(ConsumerRecord<String, String> record) {
        try {
            JsonNode jsonNode = objectMapper.readTree(record.value());
            String messageId = jsonNode.get("messageId").asText();

            if (repository.exists(messageId)) {
                logger.debug("[{}] Message already processed (messageId: {}). Skipping.",
                        consumerId, messageId);
                return;
            }

            ConsumedMessage message = new ConsumedMessage(
                    messageId,
                    record.topic(),
                    record.partition(),
                    record.offset(),
                    record.key(),
                    record.value(),
                    Instant.now(),
                    consumerGroupId
            );

            boolean saved = repository.save(message);
            if (saved) {
                logger.info("[{}] Consumed message - Topic: {}, Partition: {}, Offset: {}, Key: {}, MessageId: {}",
                        consumerId, record.topic(), record.partition(), record.offset(), record.key(), messageId);
            }
        } catch (Exception e) {
            logger.error("[{}] Failed to process record from topic {}, partition {}, offset {}: {}",
                    consumerId, record.topic(), record.partition(), record.offset(), e.getMessage());
        }
    }

    public void shutdown() {
        logger.info("[{}] Shutting down consumer...", consumerId);
        running.set(false);
    }

    @Override
    public void close() {
        if (consumer != null) {
            logger.info("[{}] Closing Kafka consumer...", consumerId);
            consumer.close();
            logger.info("[{}] Kafka consumer closed successfully", consumerId);
        }
    }
}
