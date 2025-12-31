package org.example;

import com.datastax.oss.driver.api.core.CqlSession;
import org.example.Config.CassandraConnectionManager;
import org.example.Config.SchemaInitializer;
import org.example.Repositories.CassandraAccountRepository;
import org.example.Repositories.CassandraBoardRepository;
import org.example.Repositories.CassandraPostRepository;
import org.example.Services.AccountService;
import org.example.Services.BoardService;
import org.example.Services.CommentService;
import org.example.Services.PostService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Main {
    private static final Logger logger = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        logger.info("Starting SNS Application with Cassandra backend...");

        try (CassandraConnectionManager connectionManager = CassandraConnectionManager.getInstance()) {
            CqlSession session = connectionManager.getSession();

            // Initialize schema
            SchemaInitializer.initializeSchema(session);

            // Create repositories (session lives as long as repositories)
            CassandraAccountRepository accountRepository = new CassandraAccountRepository(session);
            CassandraBoardRepository boardRepository = new CassandraBoardRepository(session);
            CassandraPostRepository postRepository = new CassandraPostRepository(session);

            // Create services
            AccountService accountService = new AccountService(accountRepository);
            BoardService boardService = new BoardService(boardRepository, accountRepository, postRepository);
            PostService postService = new PostService(postRepository, accountRepository, boardRepository);
            CommentService commentService = new CommentService(postRepository, accountRepository);

            logger.info("Application started successfully with Cassandra backend");
            logger.info("Keyspace: {}", connectionManager.getKeyspace());

            // Example usage demonstration
            demonstrateUsage(accountService, boardService, postService, commentService);

        } catch (Exception e) {
            logger.error("Application error: {}", e.getMessage(), e);
        }
    }

    private static void demonstrateUsage(AccountService accountService, BoardService boardService,
                                         PostService postService, CommentService commentService) {
        logger.info("=== SNS Application Demo ===");

        // Create an account
        var accountOpt = accountService.createAccount("demo@example.com", "password123", false);
        if (accountOpt.isPresent()) {
            var account = accountOpt.get();
            logger.info("Created account: {} ({})", account.getUsername(), account.getId());

            // Create a board
            var boardOpt = boardService.createBoard("Demo Board", account.getId());
            if (boardOpt.isPresent()) {
                var board = boardOpt.get();
                logger.info("Created board: {} ({})", board.getName(), board.getId());

                // Create a post
                var postOpt = postService.createPost(account.getId(), board.getId(), "Hello, Cassandra!");
                if (postOpt.isPresent()) {
                    var post = postOpt.get();
                    logger.info("Created post: {} ({})", post.getContent(), post.getId());

                    // Add a comment
                    var commentOpt = commentService.addComment(post.getId(), account.getId(), "First comment!");
                    if (commentOpt.isPresent()) {
                        var comment = commentOpt.get();
                        logger.info("Created comment: {} ({})", comment.getContent(), comment.getId());
                    }
                }
            }
        }

        logger.info("=== Demo Complete ===");
    }
}
