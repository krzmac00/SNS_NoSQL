package org.example.Cache;

import org.bson.types.ObjectId;

public class CacheKeyBuilder {
    private static final String PREFIX = "sns";
    private static final String SEPARATOR = ":";

    public static final String ACCOUNT = "account";
    public static final String BOARD = "board";
    public static final String POST = "post";

    public static final String EMAIL = "email";
    public static final String USERNAME = "username";
    public static final String MEMBER = "member";
    public static final String OWNER = "owner";
    public static final String CREATOR = "creator";
    public static final String BOARD_REF = "board_ref";

    public static final String ALL = "all";
    public static final String BOARDS = "boards";
    public static final String POSTS = "posts";

    private CacheKeyBuilder() {}

    // Account keys
    public static String accountById(ObjectId id) {
        return build(ACCOUNT, id.toHexString());
    }

    public static String accountByEmail(String email) {
        return build(ACCOUNT, EMAIL, email.toLowerCase());
    }

    public static String accountByUsername(String username) {
        return build(ACCOUNT, USERNAME, username.toLowerCase());
    }

    public static String allAccounts() {
        return build(ACCOUNT, ALL);
    }

    // Board keys
    public static String boardById(ObjectId id) {
        return build(BOARD, id.toHexString());
    }

    public static String allBoards() {
        return build(BOARD, ALL);
    }

    public static String boardsByMember(ObjectId accountId) {
        return build(BOARDS, MEMBER, accountId.toHexString());
    }

    public static String boardsByOwner(ObjectId ownerId) {
        return build(BOARDS, OWNER, ownerId.toHexString());
    }

    // Post keys
    public static String postById(ObjectId id) {
        return build(POST, id.toHexString());
    }

    public static String allPosts() {
        return build(POST, ALL);
    }

    public static String postsByBoard(ObjectId boardId) {
        return build(POSTS, BOARD_REF, boardId.toHexString());
    }

    public static String postsByCreator(ObjectId creatorId) {
        return build(POSTS, CREATOR, creatorId.toHexString());
    }

    // Keys for invalidation
    public static String accountPattern() {
        return PREFIX + SEPARATOR + ACCOUNT + SEPARATOR + "*";
    }

    public static String boardPattern() {
        return PREFIX + SEPARATOR + BOARD + "*";
    }

    public static String postPattern() {
        return PREFIX + SEPARATOR + POST + "*";
    }

    private static String build(String... parts) {
        StringBuilder sb = new StringBuilder(PREFIX);
        for (String part : parts) {
            sb.append(SEPARATOR).append(part);
        }
        return sb.toString();
    }
}
