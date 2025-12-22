package org.example.Repositories.Interfaces;

import org.bson.types.ObjectId;

import java.util.Optional;

public interface IPostJsonRepository {
    Optional<String> getByIdAsJson(ObjectId id);
    String getAllAsJson();
    String getByBoardAsJson(ObjectId boardId);
    String getByCreatorAsJson(ObjectId creatorId);
    Optional<String> getCommentsAsJson(ObjectId postId);
}
