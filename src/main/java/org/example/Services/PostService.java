package org.example.Services;

import org.example.Entities.Account;
import org.example.Entities.Board;
import org.example.Entities.Post;
import org.example.Repositories.CassandraAccountRepository;
import org.example.Repositories.CassandraBoardRepository;
import org.example.Repositories.CassandraPostRepository;
import org.example.Services.Interfaces.IPostService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class PostService implements IPostService {
    private static final Logger logger = LoggerFactory.getLogger(PostService.class);
    private final CassandraPostRepository postRepository;
    private final CassandraAccountRepository accountRepository;
    private final CassandraBoardRepository boardRepository;

    public PostService(CassandraPostRepository postRepository, CassandraAccountRepository accountRepository,
                       CassandraBoardRepository boardRepository) {
        this.postRepository = postRepository;
        this.accountRepository = accountRepository;
        this.boardRepository = boardRepository;
    }

    @Override
    public Optional<Post> createPost(UUID accountId, UUID boardId, String content) {
        try {
            Account account = accountRepository.getById(accountId);
            Board board = boardRepository.getById(boardId);

            if (account == null || board == null) {
                logger.warn("Account or board not found");
                return Optional.empty();
            }

            // Check if user is a member of the board
            if (!boardRepository.isMember(boardId, accountId)) {
                logger.warn("Account {} is not a member of board {}", accountId, boardId);
                return Optional.empty();
            }

            Post post = new Post(content, account, board);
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
    public boolean deletePost(UUID postId, UUID accountId) {
        try {
            Post post = postRepository.getById(postId);
            Account account = accountRepository.getById(accountId);

            if (post == null || account == null) {
                logger.warn("Post or account not found");
                return false;
            }

            // Check if user is the creator
            if (!post.getCreatorId().equals(accountId)) {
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
    public boolean updatePost(Post post, UUID accountId) {
        try {
            Post existingPost = postRepository.getById(post.getId());
            Account account = accountRepository.getById(accountId);

            if (existingPost == null || account == null) {
                logger.warn("Post or account not found");
                return false;
            }

            // Check if user is the creator
            if (!existingPost.getCreatorId().equals(accountId)) {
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
    public Optional<Post> getPostById(UUID postId) {
        return Optional.ofNullable(postRepository.getById(postId));
    }

    @Override
    public List<Post> getAllPosts() {
        return postRepository.getAll();
    }

    @Override
    public List<Post> getPostsByBoardId(UUID boardId) {
        Board board = boardRepository.getById(boardId);
        if (board == null) {
            return List.of();
        }
        return postRepository.getByBoardId(boardId);
    }

    @Override
    public List<Post> getPostsByCreatorId(UUID creatorId) {
        Account creator = accountRepository.getById(creatorId);
        if (creator == null) {
            return List.of();
        }
        return postRepository.getByCreatorId(creatorId);
    }
}
