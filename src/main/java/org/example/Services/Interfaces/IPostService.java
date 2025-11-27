package org.example.Services.Interfaces;

import org.bson.types.ObjectId;
import org.example.Entities.Post;

import java.util.List;
import java.util.Optional;

public interface IPostService {
    Optional<Post> createPost(ObjectId accountId, ObjectId boardId, String content);
    boolean deletePost(ObjectId postId, ObjectId accountId);
    boolean updatePost(Post post, ObjectId accountId);
    Optional<Post> getPostById(ObjectId postId);
    List<Post> getAllPosts();
    List<Post> getPostsByBoardId(ObjectId boardId);
    List<Post> getPostsByCreatorId(ObjectId creatorId);
}
