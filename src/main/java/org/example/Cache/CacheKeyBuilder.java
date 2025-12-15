package org.example.Cache;

import org.bson.types.ObjectId;

public final class CacheKeyBuilder {

    private CacheKeyBuilder() {
        // Utility class
    }

    // Account keys
    public static String accountById(ObjectId id) {
        return "account:id:" + id.toHexString();
    }

    public static String accountByEmail(String email) {
        return "account:email:" + email;
    }

    // Board keys
    public static String boardById(ObjectId id) {
        return "board:id:" + id.toHexString();
    }

    public static String boardsByMember(ObjectId accountId) {
        return "boards:member:" + accountId.toHexString();
    }

    public static String boardsByOwner(ObjectId ownerId) {
        return "boards:owner:" + ownerId.toHexString();
    }

    // Post keys
    public static String postById(ObjectId id) {
        return "post:id:" + id.toHexString();
    }

    public static String postsByBoard(ObjectId boardId) {
        return "posts:board:" + boardId.toHexString();
    }

    public static String postsByCreator(ObjectId accountId) {
        return "posts:creator:" + accountId.toHexString();
    }
}
