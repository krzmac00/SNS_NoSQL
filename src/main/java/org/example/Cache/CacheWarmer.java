package org.example.Cache;

import org.example.Entities.Board;
import org.example.Repositories.Cached.CachedAccountRepository;
import org.example.Repositories.Cached.CachedBoardRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class CacheWarmer {
    private static final Logger logger = LoggerFactory.getLogger(CacheWarmer.class);
    private static final int TOP_BOARDS_LIMIT = 100;

    private final CachedBoardRepository boardRepository;
    private final CachedAccountRepository accountRepository;

    public CacheWarmer(CachedBoardRepository boardRepository, CachedAccountRepository accountRepository) {
        this.boardRepository = boardRepository;
        this.accountRepository = accountRepository;
    }

    public void warmCache() {
        logger.info("Starting cache warming...");
        long startTime = System.currentTimeMillis();

        int boardsWarmed = 0;
        int accountsWarmed = 0;

        try {
            // Get all boards from MongoDB (bypasses cache)
            List<Board> allBoards = boardRepository.getMongoRepository().getAll();

            // Sort by member count (descending) and take top 100
            List<Board> topBoards = allBoards.stream()
                    .sorted(Comparator.comparing(b -> b.getMembers().size(), Comparator.reverseOrder()))
                    .limit(TOP_BOARDS_LIMIT)
                    .collect(Collectors.toList());

            logger.info("Found {} boards, warming top {} by member count", allBoards.size(), topBoards.size());

            // Warm each board (this will populate cache)
            for (Board board : topBoards) {
                try {
                    boardRepository.getById(board.getId());
                    boardsWarmed++;

                    // Also warm owner account if present
                    if (board.getOwner() != null && board.getOwner().getId() != null) {
                        try {
                            accountRepository.getById(board.getOwner().getId());
                            accountsWarmed++;
                        } catch (Exception e) {
                            logger.debug("Could not warm account {}: {}", board.getOwner().getId(), e.getMessage());
                        }
                    }
                } catch (Exception e) {
                    logger.warn("Failed to warm board {}: {}", board.getId(), e.getMessage());
                }
            }

        } catch (Exception e) {
            logger.error("Cache warming encountered an error: {}", e.getMessage());
        }

        long duration = System.currentTimeMillis() - startTime;
        logger.info("Cache warming completed in {}ms. Warmed {} boards and {} accounts", duration, boardsWarmed, accountsWarmed);
    }

    public void warmCacheAsync() {
        Thread warmerThread = new Thread(() -> {
            try {
                warmCache();
            } catch (Exception e) {
                logger.error("Async cache warming failed: {}", e.getMessage());
            }
        }, "cache-warmer");
        warmerThread.setDaemon(true);
        warmerThread.start();
    }
}
