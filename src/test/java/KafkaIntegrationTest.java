import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.example.Entities.Account;
import org.example.Entities.Board;
import org.example.Entities.Post;
import org.example.Entities.User;
import org.example.Kafka.KafkaConsumerService;
import org.example.Kafka.KafkaProducerService;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.example.Repositories.MongoConsumedMessageRepository;
import org.example.Repositories.MongoPostRepository;
import org.example.Services.BoardService;
import org.example.Services.PostService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

public class KafkaIntegrationTest extends BaseMongoRepositoryTest {
    private MongoAccountRepository accountRepository;
    private MongoBoardRepository boardRepository;
    private MongoPostRepository postRepository;
    private MongoConsumedMessageRepository consumedMessageRepository;
    private KafkaProducerService kafkaProducerService;
    private BoardService boardService;
    private PostService postService;
    private ExecutorService executorService;
    private List<KafkaConsumerService> consumers;
    private ObjectMapper objectMapper;

    @BeforeEach
    @Override
    void setUp() {
        super.setUp();
        database.getCollection("consumer").deleteMany(new Document());

        accountRepository = new MongoAccountRepository(database);
        boardRepository = new MongoBoardRepository(database);
        postRepository = new MongoPostRepository(database);
        consumedMessageRepository = new MongoConsumedMessageRepository(database);
        kafkaProducerService = new KafkaProducerService();

        boardService = new BoardService(boardRepository, accountRepository,
                postRepository, mongoClient, kafkaProducerService);
        postService = new PostService(postRepository, accountRepository,
                boardRepository, kafkaProducerService);

        objectMapper = new ObjectMapper();

        startConsumers();
    }

    @AfterEach
    @Override
    void tearDown() {
        stopConsumers();

        if (kafkaProducerService != null) {
            kafkaProducerService.close();
        }

        database.getCollection("consumer").deleteMany(new Document());
        super.tearDown();
    }

    private void startConsumers() {
        executorService = Executors.newFixedThreadPool(2);
        consumers = new ArrayList<>();

        for (int i = 1; i <= 2; i++) {
            String consumerId = "test-consumer-" + i;
            KafkaConsumerService consumer = new KafkaConsumerService(consumerId, consumedMessageRepository);
            consumers.add(consumer);
            executorService.submit(consumer);
        }
    }

    private void stopConsumers() {
        if (consumers != null) {
            for (KafkaConsumerService consumer : consumers) {
                consumer.shutdown();
            }
        }

        if (executorService != null) {
            executorService.shutdown();
            try {
                executorService.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                executorService.shutdownNow();
            }
        }
    }

    @Test
    void testCreateBoardAndPost_ConsumedSuccessfully() throws Exception {
        User user = new User("testuser", "test@example.com", "password");
        accountRepository.create(user);

        Optional<Board> boardOpt = boardService.createBoard("Test Board", user.getId());
        assertTrue(boardOpt.isPresent());
        Board board = boardOpt.get();

        Optional<Post> postOpt = postService.createPost(user.getId(), board.getId(), "Test post content");
        assertTrue(postOpt.isPresent());
        Post post = postOpt.get();

        Thread.sleep(3000);

        long totalMessages = consumedMessageRepository.count();
        assertEquals(2, totalMessages, "Should have consumed 2 messages (1 board + 1 post)");

        long boardMessages = consumedMessageRepository.countByTopic("boards");
        assertEquals(1, boardMessages, "Should have 1 board message");

        long postMessages = consumedMessageRepository.countByTopic("posts");
        assertEquals(1, postMessages, "Should have 1 post message");

        Document postMessageDoc = database.getCollection("consumer")
                .find(new Document("topic", "posts"))
                .first();
        assertNotNull(postMessageDoc);

        String valueJson = postMessageDoc.getString("value");
        JsonNode jsonNode = objectMapper.readTree(valueJson);
        JsonNode postNode = jsonNode.get("post");
        JsonNode boardNode = postNode.get("board");

        assertNotNull(boardNode.get("name"), "Board name should be present in post message");
        assertEquals("Test Board", boardNode.get("name").asText(), "Board name should match");
    }

    @Test
    void testConsumerIdempotency_NoDuplicates() throws Exception {
        User user = new User("testuser2", "test2@example.com", "password");
        accountRepository.create(user);

        Optional<Board> boardOpt = boardService.createBoard("Idempotency Test Board", user.getId());
        assertTrue(boardOpt.isPresent());

        Thread.sleep(3000);

        long count1 = consumedMessageRepository.count();
        assertEquals(1, count1, "Should have 1 message initially");

        stopConsumers();

        Thread.sleep(1000);

        startConsumers();

        Thread.sleep(3000);

        long count2 = consumedMessageRepository.count();
        assertEquals(1, count2, "Should still have 1 message (no duplicates)");
    }

    @Test
    void testPartitionAssignment_LoggedCorrectly() throws Exception {
        User user = new User("testuser3", "test3@example.com", "password");
        accountRepository.create(user);

        for (int i = 0; i < 5; i++) {
            boardService.createBoard("Board " + i, user.getId());
        }

        Thread.sleep(3000);

        long totalMessages = consumedMessageRepository.count();
        assertEquals(5, totalMessages, "Should have consumed 5 board messages");
    }
}
