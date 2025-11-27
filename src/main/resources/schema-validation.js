// Accounts
db.createCollection("accounts", {
  validator: {
    $jsonSchema: {
      bsonType: "object",
      required: ["email", "password", "accountType", "version"],
      properties: {
        email: {
          bsonType: "string",
          pattern: "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$",
          description: "Must be a valid email"
        },
        password: {
          bsonType: "string",
          minLength: 6,
          description: "Password must be at least 6 characters"
        },
        accountType: {
          enum: ["USER", "ADMIN"],
          description: "Must be USER or ADMIN"
        },
        version: {
          bsonType: "int",
          minimum: 0
        },
        boardIds: {
          bsonType: "array",
          items: { bsonType: "objectId" }
        }
      }
    }
  },
  validationLevel: "strict",
  validationAction: "error"
});

db.accounts.createIndex({ "email": 1 }, { unique: true });

// Boards
db.createCollection("boards", {
  validator: {
    $jsonSchema: {
      bsonType: "object",
      required: ["name", "version"],
      properties: {
        name: {
          bsonType: "string",
          minLength: 1,
          maxLength: 100
        },
        version: {
          bsonType: "int",
          minimum: 0
        },
        memberIds: {
          bsonType: "array",
          items: { bsonType: "objectId" }
        }
      }
    }
  }
});

// Posts
db.createCollection("posts", {
  validator: {
    $jsonSchema: {
      bsonType: "object",
      required: ["content", "creatorId", "boardId", "version"],
      properties: {
        content: {
          bsonType: "string",
          minLength: 1
        },
        creatorId: { bsonType: "objectId" },
        boardId: { bsonType: "objectId" },
        version: {
          bsonType: "int",
          minimum: 0
        },
        comments: {
          bsonType: "array",
          items: {
            bsonType: "object",
            required: ["_id", "content", "creatorId", "version"],
            properties: {
              _id: { bsonType: "objectId" },
              content: {
                bsonType: "string",
                minLength: 1
              },
              creatorId: { bsonType: "objectId" },
              version: {
                bsonType: "int",
                minimum: 0
              }
            }
          }
        }
      }
    }
  }
});

// Indexes
db.posts.createIndex({ "boardId": 1 });
db.posts.createIndex({ "creatorId": 1 });
db.boards.createIndex({ "memberIds": 1 });
