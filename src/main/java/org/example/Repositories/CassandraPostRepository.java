package org.example.Repositories;

import com.datastax.oss.driver.api.core.CqlSession;
import org.example.Dao.*;
import org.example.Entities.*;
import org.example.Mappers.SnsMapper;
import org.example.Repositories.Interfaces.IPostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class CassandraPostRepository implements IPostRepository {
    private static final Logger logger = LoggerFactory.getLogger(CassandraPostRepository.class);
    private final CqlSession session;
    private final PostDao postDao;
    private final PostByBoardDao postByBoardDao;
    private final PostByCreatorDao postByCreatorDao;
    private final CommentDao commentDao;
    private final PostReactionDao postReactionDao;
    private final CommentReactionDao commentReactionDao;

    public CassandraPostRepository(CqlSession session) {
        this.session = session;
        SnsMapper mapper = SnsMapper.builder(session).build();
        this.postDao = mapper.postDao();
        this.postByBoardDao = mapper.postByBoardDao();
        this.postByCreatorDao = mapper.postByCreatorDao();
        this.commentDao = mapper.commentDao();
        this.postReactionDao = mapper.postReactionDao();
        this.commentReactionDao = mapper.commentReactionDao();
    }

    @Override
    public void create(Post post) {
        if (post.getId() == null) {
            post.setId(UUID.randomUUID());
        }
        // Write to all three tables
        postDao.save(post);
        postByBoardDao.save(PostByBoard.fromPost(post));
        postByCreatorDao.save(PostByCreator.fromPost(post));
        logger.info("Created post with id: {}", post.getId());
    }

    @Override
    public Post getById(UUID id) {
        return postDao.findById(id);
    }

    @Override
    public List<Post> getAll() {
        List<Post> posts = new ArrayList<>();
        postDao.findAll().forEach(posts::add);
        return posts;
    }

    @Override
    public List<Post> getByBoardId(UUID boardId) {
        List<Post> posts = new ArrayList<>();
        postByBoardDao.findByBoardId(boardId).forEach(pbb -> posts.add(pbb.toPost()));
        return posts;
    }

    @Override
    public List<Post> getByCreatorId(UUID creatorId) {
        List<Post> posts = new ArrayList<>();
        postByCreatorDao.findByCreatorId(creatorId).forEach(pbc -> posts.add(pbc.toPost()));
        return posts;
    }

    @Override
    public boolean update(Post post) {
        try {
            Post existing = postDao.findById(post.getId());
            if (existing == null) {
                return false;
            }

            post.setVersion(existing.getVersion() + 1);

            // Update all tables - delete old entries and insert new
            postByBoardDao.deleteByBoardIdAndCreatedAtAndId(
                    existing.getBoardId(), existing.getCreatedAt(), existing.getId());
            postByCreatorDao.deleteByCreatorIdAndCreatedAtAndId(
                    existing.getCreatorId(), existing.getCreatedAt(), existing.getId());

            // Insert updated entries
            postDao.update(post);
            postByBoardDao.save(PostByBoard.fromPost(post));
            postByCreatorDao.save(PostByCreator.fromPost(post));

            return true;
        } catch (Exception e) {
            logger.error("Error updating post: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean delete(UUID id) {
        try {
            Post post = postDao.findById(id);
            if (post == null) {
                return false;
            }

            // Delete from all tables
            postDao.delete(post);
            postByBoardDao.deleteByBoardIdAndCreatedAtAndId(
                    post.getBoardId(), post.getCreatedAt(), post.getId());
            postByCreatorDao.deleteByCreatorIdAndCreatedAtAndId(
                    post.getCreatorId(), post.getCreatedAt(), post.getId());

            // Also delete all comments and reactions for this post
            commentDao.deleteByPostId(id);
            postReactionDao.deleteByPostId(id);

            logger.info("Deleted post with id: {}", id);
            return true;
        } catch (Exception e) {
            logger.error("Error deleting post: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public void deleteByBoardId(UUID boardId) {
        // Get all posts for this board and delete them
        List<PostByBoard> posts = new ArrayList<>();
        postByBoardDao.findByBoardId(boardId).forEach(posts::add);

        for (PostByBoard pbb : posts) {
            // Delete from main posts table
            Post post = postDao.findById(pbb.getId());
            if (post != null) {
                postDao.delete(post);
            }
            // Delete from posts_by_creator
            postByCreatorDao.deleteByCreatorIdAndCreatedAtAndId(
                    pbb.getCreatorId(), pbb.getCreatedAt(), pbb.getId());
            // Delete comments and reactions
            commentDao.deleteByPostId(pbb.getId());
            postReactionDao.deleteByPostId(pbb.getId());
        }
        // Delete all from posts_by_board
        postByBoardDao.deleteByBoardId(boardId);
        logger.info("Deleted all posts for board: {}", boardId);
    }

    @Override
    public boolean addComment(UUID postId, Comment comment) {
        try {
            comment.setPostId(postId);
            if (comment.getId() == null) {
                comment.setId(UUID.randomUUID());
            }
            commentDao.save(comment);
            logger.info("Added comment {} to post {}", comment.getId(), postId);
            return true;
        } catch (Exception e) {
            logger.error("Error adding comment: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean deleteComment(UUID postId, UUID commentId) {
        try {
            // Find the comment first to get createdAt for deletion
            List<Comment> comments = new ArrayList<>();
            commentDao.findByPostId(postId).forEach(comments::add);

            Optional<Comment> commentOpt = comments.stream()
                    .filter(c -> c.getId().equals(commentId))
                    .findFirst();

            if (commentOpt.isPresent()) {
                Comment comment = commentOpt.get();
                commentDao.deleteByPostIdAndCreatedAtAndId(postId, comment.getCreatedAt(), commentId);
                // Also delete any reactions to this comment
                commentReactionDao.deleteByPostIdAndCommentId(postId, commentId);
                logger.info("Deleted comment {} from post {}", commentId, postId);
                return true;
            }
            return false;
        } catch (Exception e) {
            logger.error("Error deleting comment: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public boolean updateComment(UUID postId, UUID commentId, String content) {
        try {
            List<Comment> comments = new ArrayList<>();
            commentDao.findByPostId(postId).forEach(comments::add);

            Optional<Comment> commentOpt = comments.stream()
                    .filter(c -> c.getId().equals(commentId))
                    .findFirst();

            if (commentOpt.isPresent()) {
                Comment comment = commentOpt.get();
                comment.setContent(content);
                comment.setVersion(comment.getVersion() + 1);
                commentDao.update(comment);
                logger.info("Updated comment {} in post {}", commentId, postId);
                return true;
            }
            return false;
        } catch (Exception e) {
            logger.error("Error updating comment: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public List<Comment> getCommentsByPostId(UUID postId) {
        List<Comment> comments = new ArrayList<>();
        commentDao.findByPostId(postId).forEach(comments::add);
        return comments;
    }

    @Override
    public void close() {
        logger.info("CassandraPostRepository closed");
    }
}
