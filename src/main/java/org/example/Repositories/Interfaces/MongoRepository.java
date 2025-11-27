package org.example.Repositories.Interfaces;

import org.bson.types.ObjectId;

import java.util.List;

public interface MongoRepository<T> {
    void create(T entity);
    T getById(ObjectId id);
    List<T> getAll();
    boolean update(T entity);
    boolean delete(ObjectId id);
}
