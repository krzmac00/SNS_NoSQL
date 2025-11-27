package org.example.Entities;

public class Admin extends Account {
    private static final String ACCOUNT_TYPE = "ADMIN";

    public Admin() {
        super();
    }

    public Admin(String email, String password) {
        super(email, password);
    }

    @Override
    public String getAccountType() {
        return ACCOUNT_TYPE;
    }
}
