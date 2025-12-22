package org.example.Repositories.Interfaces;

import org.bson.types.ObjectId;

import java.util.Optional;

public interface IBoardJsonRepository {
    Optional<String> getByIdAsJson(ObjectId id);
    String getAllAsJson();
    String getBoardsByMemberAsJson(ObjectId accountId);
    String getBoardsByOwnerAsJson(ObjectId ownerId);
    Optional<String> getPostsAsJson(ObjectId boardId);
    Optional<String> getMembersAsJson(ObjectId boardId);
}
