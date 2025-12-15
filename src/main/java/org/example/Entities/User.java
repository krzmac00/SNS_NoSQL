package org.example.Entities;

public class User extends Account {
    private static final String ACCOUNT_TYPE = "USER";

    public User() {
        super();
    }

    public User(String username, String email, String password) {
        super(username, email, password);
    }

    @Override
    public String getAccountType() {
        return ACCOUNT_TYPE;
    }
}
