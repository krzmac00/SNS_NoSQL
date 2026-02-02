package org.example.Kafka;

import com.mongodb.client.MongoDatabase;
import org.example.Config.MongoDBConnectionManager;
import org.example.Repositories.MongoConsumedMessageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class ConsumerRunner {
    private static final Logger logger = LoggerFactory.getLogger(ConsumerRunner.class);
    private static final int NUM_CONSUMERS = 2;

    public static void main(String[] args) {
        logger.info("Starting Kafka Consumer Group with {} consumers", NUM_CONSUMERS);

        MongoDBConnectionManager connectionManager = MongoDBConnectionManager.getInstance();
        MongoDatabase database = connectionManager.getDatabase();
        MongoConsumedMessageRepository repository = new MongoConsumedMessageRepository(database);

        ExecutorService executorService = Executors.newFixedThreadPool(NUM_CONSUMERS);
        List<KafkaConsumerService> consumers = new ArrayList<>();

        for (int i = 1; i <= NUM_CONSUMERS; i++) {
            String consumerId = "consumer-" + i;
            KafkaConsumerService consumerService = new KafkaConsumerService(consumerId, repository);
            consumers.add(consumerService);
            executorService.submit(consumerService);
            logger.info("Started consumer: {}", consumerId);
        }

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("Shutdown signal received. Stopping all consumers...");

            for (KafkaConsumerService consumer : consumers) {
                consumer.shutdown();
            }

            executorService.shutdown();
            try {
                if (!executorService.awaitTermination(10, TimeUnit.SECONDS)) {
                    executorService.shutdownNow();
                }
            } catch (InterruptedException e) {
                executorService.shutdownNow();
            }

            connectionManager.close();
            logger.info("All consumers stopped. Application shutdown complete.");
        }));

        logger.info("Consumer group running. Press Ctrl+C to stop.");
    }
}
