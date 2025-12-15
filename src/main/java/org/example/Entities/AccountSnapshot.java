package org.example.Entities;

import org.bson.types.ObjectId;

public class AccountSnapshot {
    private ObjectId id;
    private String username;
    private String email;

    public AccountSnapshot() {
    }

    public AccountSnapshot(ObjectId id, String username, String email) {
        this.id = id;
        this.username = username;
        this.email = email;
    }

    public static AccountSnapshot fromAccount(Account account) {
        return new AccountSnapshot(account.getId(), account.getUsername(), account.getEmail());
    }

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
