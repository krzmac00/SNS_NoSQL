package org.example.Kafka;

import org.apache.avro.specific.SpecificRecord;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.example.Entities.ConsumedMessage;
import org.example.Repositories.MongoConsumedMessageRepository;
import org.example.kafka.events.BoardCreated;
import org.example.kafka.events.PostCreated;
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
    private final KafkaConsumer<String, SpecificRecord> consumer;
    private final MongoConsumedMessageRepository repository;
    private final String consumerId;
    private final String consumerGroupId;
    private final AtomicBoolean running = new AtomicBoolean(true);

    public KafkaConsumerService(String consumerId, MongoConsumedMessageRepository repository) {
        this.consumerId = consumerId;
        this.repository = repository;
        Properties config = loadConfiguration();
        this.consumer = new KafkaConsumer<>(config);
        this.consumerGroupId = config.getProperty("group.id");

        String boardsTopic = config.getProperty("topic.boards", "boards");
        String postsTopic = config.getProperty("topic.posts", "posts");
        consumer.subscribe(Arrays.asList(boardsTopic, postsTopic));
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
            consumerProps.put("schema.registry.url", props.getProperty("schema.registry.url"));
            consumerProps.put("group.id", props.getProperty("consumer.group.id"));
            consumerProps.put("auto.offset.reset", props.getProperty("consumer.auto.offset.reset"));
            consumerProps.put("enable.auto.commit", props.getProperty("consumer.enable.auto.commit"));
            consumerProps.put("isolation.level", props.getProperty("consumer.isolation.level"));
            consumerProps.put("key.deserializer", props.getProperty("consumer.key.deserializer"));
            consumerProps.put("value.deserializer", props.getProperty("consumer.value.deserializer"));
            consumerProps.put("max.poll.records", props.getProperty("consumer.max.poll.records"));
            consumerProps.put("specific.avro.reader", props.getProperty("consumer.specific.avro.reader", "true"));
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
        try {
            while (running.get()) {
                ConsumerRecords<String, SpecificRecord> records = consumer.poll(Duration.ofSeconds(1));

                if (!records.isEmpty()) {
                    logger.info("[{}] Currently assigned partitions: {}",
                            consumerId, consumer.assignment());
                }

                for (ConsumerRecord<String, SpecificRecord> record : records) {
                    processRecord(record);
                }

                if (!records.isEmpty()) {
                    consumer.commitSync();
                    logger.debug("[{}] Committed offsets for {} records", consumerId, records.count());
                }
            }
        } catch (Exception e) {
            logger.error("[{}] Error in Avro consumer loop: {}", consumerId, e.getMessage(), e);
        } finally {
            close();
        }
    }

    private void processRecord(ConsumerRecord<String, SpecificRecord> record) {
        try {
            SpecificRecord avroRecord = record.value();
            String messageId = extractMessageId(avroRecord);

            if (repository.exists(messageId)) {
                logger.debug("[{}] Message already processed (messageId: {}). Skipping.",
                        consumerId, messageId);
                return;
            }
            String jsonValue = avroRecord.toString();

            ConsumedMessage message = new ConsumedMessage(
                    messageId,
                    record.topic(),
                    record.partition(),
                    record.offset(),
                    record.key(),
                    jsonValue,
                    Instant.now(),
                    consumerGroupId
            );

            boolean saved = repository.save(message);
            if (saved) {
                logger.info("[{}] Consumed Avro message - Topic: {}, Partition: {}, Offset: {}, Key: {}, MessageId: {}, Schema: {}",
                        consumerId, record.topic(), record.partition(), record.offset(),
                        record.key(), messageId, avroRecord.getSchema().getName());
            }
        } catch (Exception e) {
            logger.error("[{}] Failed to process Avro record from topic {}, partition {}, offset {}: {}",
                    consumerId, record.topic(), record.partition(), record.offset(), e.getMessage());
        }
    }

    private String extractMessageId(SpecificRecord record) {
        if (record instanceof BoardCreated) {
            return ((BoardCreated) record).getMessageId().toString();
        } else if (record instanceof PostCreated) {
            return ((PostCreated) record).getMessageId().toString();
        } else {
            throw new IllegalArgumentException("Unknown Avro record type: " + record.getClass().getName());
        }
    }

    public void shutdown() {
        running.set(false);
    }

    @Override
    public void close() {
        if (consumer != null) {
            logger.info("[{}] Closing Kafka Avro consumer...", consumerId);
            consumer.close();
            logger.info("[{}] Kafka Avro consumer closed successfully", consumerId);
        }
    }
}
