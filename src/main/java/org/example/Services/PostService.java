package org.example.Services;

import org.bson.types.ObjectId;
import org.example.Entities.*;
import org.example.Repositories.Cached.CachedAccountRepository;
import org.example.Repositories.Cached.CachedBoardRepository;
import org.example.Repositories.Cached.CachedPostRepository;
import org.example.Services.Interfaces.IPostService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class PostService implements IPostService {
    private static final Logger logger = LoggerFactory.getLogger(PostService.class);
    private final CachedPostRepository postRepository;
    private final CachedAccountRepository accountRepository;
    private final CachedBoardRepository boardRepository;

    public PostService(CachedPostRepository postRepository, CachedAccountRepository accountRepository,
                       CachedBoardRepository boardRepository) {
        this.postRepository = postRepository;
        this.accountRepository = accountRepository;
        this.boardRepository = boardRepository;
    }

    @Override
    public Optional<Post> createPost(ObjectId accountId, ObjectId boardId, String content) {
        try {
            Account account = accountRepository.getById(accountId);
            Board board = boardRepository.getById(boardId);

            if (account == null || board == null) {
                logger.warn("Account or board not found");
                return Optional.empty();
            }

            boolean isMember = board.getMembers().stream()
                    .anyMatch(m -> m.getAccount().getId().equals(accountId));
            if (!isMember) {
                logger.warn("Account {} is not a member of board {}", accountId, boardId);
                return Optional.empty();
            }

            AccountSnapshot creatorSnapshot = AccountSnapshot.fromAccount(account);
            BoardSnapshot boardSnapshot = BoardSnapshot.fromBoard(board);
            Post post = new Post(content, creatorSnapshot, boardSnapshot);
            post.setCreatedAt(Instant.now());
            postRepository.create(post);
            logger.info("Created post with id: {}", post.getId());
            return Optional.of(post);
        } catch (Exception e) {
            logger.error("Error creating post: {}", e.getMessage());
            return Optional.empty();
        }
    }

    @Override
    public boolean deletePost(ObjectId postId, ObjectId accountId) {
        try {
            Post post = postRepository.getById(postId);
            Account account = accountRepository.getById(accountId);

            if (post == null || account == null) {
                logger.warn("Post or account not found");
                return false;
            }

            if (!post.getCreator().getId().equals(accountId)) {
                logger.warn("Account {} is not the creator of post {}", accountId, postId);
                return false;
            }

            boolean deleted = postRepository.delete(postId);
            if (deleted) {
                logger.info("Deleted post with id: {}", postId);
            }
            return deleted;
        } catch (Exception e) {
            logger.error("Error deleting post: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean updatePost(Post post, ObjectId accountId) {
        try {
            Post existingPost = postRepository.getById(post.getId());
            Account account = accountRepository.getById(accountId);

            if (existingPost == null || account == null) {
                logger.warn("Post or account not found");
                return false;
            }

            if (!existingPost.getCreator().getId().equals(accountId)) {
                logger.warn("Account {} is not the creator of post {}", accountId, post.getId());
                return false;
            }

            existingPost.setContent(post.getContent());
            return postRepository.update(existingPost);
        } catch (Exception e) {
            logger.error("Error updating post: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public Optional<Post> getPostById(ObjectId postId) {
        return Optional.ofNullable(postRepository.getById(postId));
    }

    @Override
    public List<Post> getAllPosts() {
        return postRepository.getAll();
    }

    @Override
    public List<Post> getPostsByBoardId(ObjectId boardId) {
        Board board = boardRepository.getById(boardId);
        if (board == null) {
            return List.of();
        }
        return postRepository.getByBoard(board);
    }

    @Override
    public List<Post> getPostsByCreatorId(ObjectId creatorId) {
        Account creator = accountRepository.getById(creatorId);
        if (creator == null) {
            return List.of();
        }
        return postRepository.getByCreator(creator);
    }
}
