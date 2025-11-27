package org.example.Entities;

import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.ArrayList;
import java.util.List;

public abstract class Account {
    private ObjectId id;
    private String email;
    private String password;
    private int version;
    private List<ObjectId> boardIds;

    public Account() {
        this.boardIds = new ArrayList<>();
        this.version = 0;
    }

    public Account(String email, String password) {
        this.email = email;
        this.password = password;
        this.boardIds = new ArrayList<>();
        this.version = 0;
    }

    public abstract String getAccountType();

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public List<ObjectId> getBoardIds() {
        return boardIds;
    }

    public void setBoardIds(List<ObjectId> boardIds) {
        this.boardIds = boardIds;
    }

    public void addBoardId(ObjectId boardId) {
        if (!this.boardIds.contains(boardId)) {
            this.boardIds.add(boardId);
        }
    }

    public void removeBoardId(ObjectId boardId) {
        this.boardIds.remove(boardId);
    }

    public Document toDocument() {
        Document doc = new Document();
        if (id != null) {
            doc.append("_id", id);
        }
        doc.append("email", email)
           .append("password", password)
           .append("accountType", getAccountType())
           .append("version", version)
           .append("boardIds", boardIds);
        return doc;
    }

    public static Account fromDocument(Document doc) {
        if (doc == null) {
            return null;
        }
        String accountType = doc.getString("accountType");
        Account account;
        if ("ADMIN".equals(accountType)) {
            account = new Admin();
        } else {
            account = new User();
        }
        account.setId(doc.getObjectId("_id"));
        account.setEmail(doc.getString("email"));
        account.setPassword(doc.getString("password"));
        account.setVersion(doc.getInteger("version", 0));
        List<ObjectId> boardIds = doc.getList("boardIds", ObjectId.class);
        account.setBoardIds(boardIds != null ? new ArrayList<>(boardIds) : new ArrayList<>());
        return account;
    }
}
