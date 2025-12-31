package org.example.Services.Interfaces;

import org.example.Entities.Post;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IPostService {
    Optional<Post> createPost(UUID accountId, UUID boardId, String content);
    boolean deletePost(UUID postId, UUID accountId);
    boolean updatePost(Post post, UUID accountId);
    Optional<Post> getPostById(UUID postId);
    List<Post> getAllPosts();
    List<Post> getPostsByBoardId(UUID boardId);
    List<Post> getPostsByCreatorId(UUID creatorId);
}
