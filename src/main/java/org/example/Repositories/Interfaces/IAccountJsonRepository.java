package org.example.Repositories.Interfaces;

import org.bson.types.ObjectId;

import java.util.Optional;

public interface IAccountJsonRepository {
    Optional<String> getByIdAsJson(ObjectId id);
    Optional<String> getByEmailAsJson(String email);
    Optional<String> getByUsernameAsJson(String username);
    String getAllAsJson();
}
