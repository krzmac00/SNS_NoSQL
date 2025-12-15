package org.example.Entities;

import org.bson.types.ObjectId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class Board {
    private ObjectId id;
    private String name;
    private AccountSnapshot owner;
    private Instant createdAt;
    private int version;
    private final List<BoardMember> members = new ArrayList<>();
    private final List<Post> posts = new ArrayList<>();

    public Board() {
        this.version = 0;
    }

    public Board(String name, AccountSnapshot owner) {
        this.name = name;
        this.owner = owner;
        this.version = 0;
    }

    public AccountSnapshot getOwner() {
        return owner;
    }

    public void setOwner(AccountSnapshot owner) {
        this.owner = owner;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public List<BoardMember> getMembers() {
        return members;
    }

    public void clearAndAddAllMembers(List<BoardMember> members) {
        this.members.clear();
        if (members != null) {
            this.members.addAll(members);
        }
    }

    public void addMember(BoardMember member) {
        if (this.members.stream().noneMatch(m -> m.getAccount().getId().equals(member.getAccount().getId()))) {
            this.members.add(member);
        }
    }

    public void removeMember(ObjectId accountId) {
        this.members.removeIf(m -> m.getAccount().getId().equals(accountId));
    }

    public List<Post> getPosts() {
        return posts;
    }

    public void clearAndAddAllPosts(List<Post> posts) {
        this.posts.clear();
        if (posts != null) {
            this.posts.addAll(posts);
        }
    }

    public void addPost(Post post) {
        this.posts.add(post);
    }

    public void removePost(ObjectId postId) {
        this.posts.removeIf(p -> p.getId().equals(postId));
    }
}
