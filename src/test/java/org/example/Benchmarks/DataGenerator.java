package org.example.Benchmarks;

import com.mongodb.client.MongoDatabase;
import org.example.Config.MongoDBConnectionManager;
import org.example.Entities.*;
import org.example.Repositories.MongoAccountRepository;
import org.example.Repositories.MongoBoardRepository;
import org.example.Repositories.MongoPostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Klasa wygenerowana przez Claude Sonnet 4.5
 * Generator danych testowych do wypełnienia bazy MongoDB
 * Tworzy realistyczne ilości danych dla testów wydajnościowych:
 * - 10,000 użytkowników
 * - 1,000 boardów (z różną ilością członków: 5-50)
 * - 50,000 postów (z różną ilością komentarzy: 0-20)
 */
public class DataGenerator {
    private static final Logger logger = LoggerFactory.getLogger(DataGenerator.class);
    private static final Random random = new Random(42); // Fixed seed dla powtarzalności

    private static final int ACCOUNTS_COUNT = 10_000;
    private static final int BOARDS_COUNT = 1_000;
    private static final int POSTS_PER_BOARD = 50;
    private static final int MAX_COMMENTS_PER_POST = 20;
    private static final int MIN_MEMBERS_PER_BOARD = 5;
    private static final int MAX_MEMBERS_PER_BOARD = 50;

    private final MongoAccountRepository accountRepository;
    private final MongoBoardRepository boardRepository;
    private final MongoPostRepository postRepository;

    private final List<Account> createdAccounts = new ArrayList<>();
    private final List<Board> createdBoards = new ArrayList<>();
    private final List<Post> createdPosts = new ArrayList<>();

    public DataGenerator(MongoDatabase database) {
        this.accountRepository = new MongoAccountRepository(database);
        this.boardRepository = new MongoBoardRepository(database);
        this.postRepository = new MongoPostRepository(database);
    }

    public void generateAllData() {
        logger.info("=== Starting data generation ===");
        long startTime = System.currentTimeMillis();

        generateAccounts();
        generateBoards();
        generatePosts();

        long duration = System.currentTimeMillis() - startTime;
        logger.info("=== Data generation completed in {}ms ===", duration);
        printStatistics();
    }

    /**
     * Generuje 10,000 użytkowników (90% USER, 10% ADMIN)
     */
    private void generateAccounts() {
        logger.info("Generating {} accounts...", ACCOUNTS_COUNT);
        long start = System.currentTimeMillis();

        for (int i = 0; i < ACCOUNTS_COUNT; i++) {
            boolean isAdmin = i % 10 == 0; // 10% admins
            String username = "user_" + i;
            String email = "user" + i + "@benchmark.com";
            String password = "password" + i;

            Account account;
            if (isAdmin) {
                account = new Admin(username, email, password);
            } else {
                account = new User(username, email, password);
            }
            account.setCreatedAt(Instant.now().minusSeconds(random.nextInt(365 * 24 * 3600))); // Last year

            accountRepository.create(account);
            createdAccounts.add(account);

            if ((i + 1) % 1000 == 0) {
                logger.info("Created {} accounts", i + 1);
            }
        }

        long duration = System.currentTimeMillis() - start;
        logger.info("Generated {} accounts in {}ms ({} ms/account)",
                ACCOUNTS_COUNT, duration, duration / ACCOUNTS_COUNT);
    }

    /**
     * Generuje 1,000 boardów z członkami (5-50 członków każdy)
     */
    private void generateBoards() {
        logger.info("Generating {} boards...", BOARDS_COUNT);
        long start = System.currentTimeMillis();

        for (int i = 0; i < BOARDS_COUNT; i++) {
            // Losowy owner
            Account owner = createdAccounts.get(random.nextInt(createdAccounts.size()));
            AccountSnapshot ownerSnapshot = AccountSnapshot.fromAccount(owner);

            Board board = new Board("Board_" + i, ownerSnapshot);
            board.setCreatedAt(Instant.now().minusSeconds(random.nextInt(180 * 24 * 3600))); // Last 6 months

            // Dodaj owner jako członka
            BoardMember ownerMember = BoardMember.fromAccount(owner, board.getCreatedAt());
            board.addMember(ownerMember);

            // Dodaj losową liczbę członków
            int memberCount = MIN_MEMBERS_PER_BOARD + random.nextInt(MAX_MEMBERS_PER_BOARD - MIN_MEMBERS_PER_BOARD);
            for (int j = 0; j < memberCount; j++) {
                Account member = createdAccounts.get(random.nextInt(createdAccounts.size()));
                if (board.getMembers().stream().noneMatch(m -> m.getAccount().getId().equals(member.getId()))) {
                    Instant joinedAt = board.getCreatedAt().plusSeconds(random.nextInt(86400 * 30));
                    BoardMember boardMember = BoardMember.fromAccount(member, joinedAt);
                    board.addMember(boardMember);
                }
            }

            boardRepository.create(board);
            createdBoards.add(board);

            if ((i + 1) % 100 == 0) {
                logger.info("Created {} boards", i + 1);
            }
        }

        long duration = System.currentTimeMillis() - start;
        logger.info("Generated {} boards in {}ms ({} ms/board)",
                BOARDS_COUNT, duration, duration / BOARDS_COUNT);
    }

    /**
     * Generuje 50,000 postów (50 na board) z komentarzami (0-20 na post)
     */
    private void generatePosts() {
        logger.info("Generating {} posts...", BOARDS_COUNT * POSTS_PER_BOARD);
        long start = System.currentTimeMillis();
        int totalPosts = 0;

        for (Board board : createdBoards) {
            for (int i = 0; i < POSTS_PER_BOARD; i++) {
                // Losowy członek jako creator
                BoardMember randomMember = board.getMembers().get(random.nextInt(board.getMembers().size()));
                AccountSnapshot creatorSnapshot = randomMember.getAccount();
                BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(board);

                Post post = new Post("Post content " + totalPosts + " - Lorem ipsum dolor sit amet",
                        creatorSnapshot, boardSnapshot);
                post.setCreatedAt(board.getCreatedAt().plusSeconds(random.nextInt(86400 * 30)));

                // Dodaj losową liczbę komentarzy
                int commentCount = random.nextInt(MAX_COMMENTS_PER_POST + 1);
                for (int j = 0; j < commentCount; j++) {
                    BoardMember commenter = board.getMembers().get(random.nextInt(board.getMembers().size()));
                    Comment comment = new Comment("Comment " + j + " on post " + totalPosts,
                            commenter.getAccount());
                    comment.setCreatedAt(post.getCreatedAt().plusSeconds(random.nextInt(86400)));
                    post.addComment(comment);
                }

                // Dodaj losową liczbę reakcji (10-30% członków)
                int reactionCount = board.getMembers().size() / random.nextInt(3, 10);
                for (int j = 0; j < reactionCount; j++) {
                    BoardMember reactor = board.getMembers().get(random.nextInt(board.getMembers().size()));
                    ReactionType type = random.nextBoolean() ? ReactionType.LIKE : ReactionType.DISLIKE;
                    Reaction reaction = Reaction.create(
                            new User(reactor.getAccount().getUsername(),
                                    reactor.getAccount().getEmail(), "pass"),
                            type
                    );
                    post.addReaction(reaction);
                }

                postRepository.create(post);
                createdPosts.add(post);
                totalPosts++;
            }

            if ((createdBoards.indexOf(board) + 1) % 100 == 0) {
                logger.info("Created posts for {} boards ({} posts total)",
                        createdBoards.indexOf(board) + 1, totalPosts);
            }
        }

        long duration = System.currentTimeMillis() - start;
        logger.info("Generated {} posts in {}ms ({} ms/post)",
                totalPosts, duration, duration / totalPosts);
    }

    private void printStatistics() {
        int totalComments = createdPosts.stream()
                .mapToInt(p -> p.getComments().size())
                .sum();

        int totalReactions = createdPosts.stream()
                .mapToInt(p -> p.getReactions().size())
                .sum();

        int totalMembers = createdBoards.stream()
                .mapToInt(b -> b.getMembers().size())
                .sum();

        double avgMembersPerBoard = (double) totalMembers / createdBoards.size();
        double avgCommentsPerPost = (double) totalComments / createdPosts.size();
        double avgReactionsPerPost = (double) totalReactions / createdPosts.size();

        logger.info("\n=== GENERATED DATA STATISTICS ===");
        logger.info("Accounts: {}", createdAccounts.size());
        logger.info("Boards: {}", createdBoards.size());
        logger.info("Posts: {}", createdPosts.size());
        logger.info("Comments: {}", totalComments);
        logger.info("Reactions: {}", totalReactions);
        logger.info("Avg members per board: {}", String.format("%.2f", avgMembersPerBoard));
        logger.info("Avg comments per post: {}", String.format("%.2f", avgCommentsPerPost));
        logger.info("Avg reactions per post: {}", String.format("%.2f", avgReactionsPerPost));
        logger.info("=================================\n");
    }

    public void cleanupAllData() {
        logger.info("=== Cleaning up generated data ===");

        // Delete in reverse order of creation
        for (Post post : createdPosts) {
            postRepository.delete(post.getId());
        }
        logger.info("Deleted {} posts", createdPosts.size());

        for (Board board : createdBoards) {
            boardRepository.delete(board.getId());
        }
        logger.info("Deleted {} boards", createdBoards.size());

        for (Account account : createdAccounts) {
            accountRepository.delete(account.getId());
        }
        logger.info("Deleted {} accounts", createdAccounts.size());

        logger.info("=== Cleanup completed ===");
    }

    public List<Account> getCreatedAccounts() {
        return createdAccounts;
    }

    public List<Board> getCreatedBoards() {
        return createdBoards;
    }

    public List<Post> getCreatedPosts() {
        return createdPosts;
    }

    public static void main(String[] args) {
        MongoDBConnectionManager mongoManager = MongoDBConnectionManager.getInstance();
        MongoDatabase database = mongoManager.getDatabase();

        DataGenerator generator = new DataGenerator(database);

        try {
            generator.generateAllData();
            logger.info("Data generation completed. Press Enter to cleanup...");
            System.in.read();
            generator.cleanupAllData();
        } catch (Exception e) {
            logger.error("Error during data generation: {}", e.getMessage(), e);
        } finally {
            MongoDBConnectionManager.resetInstance();
        }
    }
}