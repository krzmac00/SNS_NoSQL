// Embedded Account schema (shallow - without nested boards)
const embeddedAccountSchema = {
  bsonType: "object",
  required: ["_id", "email", "password", "accountType", "version"],
  properties: {
    _id: { bsonType: "objectId" },
    email: {
      bsonType: "string",
      pattern: "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$"
    },
    password: {
      bsonType: "string",
      minLength: 6
    },
    accountType: {
      enum: ["USER", "ADMIN"]
    },
    createdAt: {
      bsonType: "date"
    },
    version: {
      bsonType: "int",
      minimum: 0
    },
    boards: {
      bsonType: "array"
    }
  }
};

// Embedded Board schema (shallow - without nested members)
const embeddedBoardSchema = {
  bsonType: "object",
  required: ["_id", "name", "owner", "version"],
  properties: {
    _id: { bsonType: "objectId" },
    name: {
      bsonType: "string",
      minLength: 1,
      maxLength: 100
    },
    owner: embeddedAccountSchema,
    createdAt: {
      bsonType: "date"
    },
    version: {
      bsonType: "int",
      minimum: 0
    },
    members: {
      bsonType: "array"
    }
  }
};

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
        createdAt: {
          bsonType: "date",
          description: "Account creation timestamp"
        },
        version: {
          bsonType: "int",
          minimum: 0
        },
        boards: {
          bsonType: "array",
          items: embeddedBoardSchema,
          description: "Embedded board documents"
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
      required: ["name", "owner", "version"],
      properties: {
        name: {
          bsonType: "string",
          minLength: 1,
          maxLength: 100
        },
        owner: {
          bsonType: "object",
          required: ["_id", "email", "password", "accountType", "version"],
          properties: {
            _id: { bsonType: "objectId" },
            email: {
              bsonType: "string",
              pattern: "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$"
            },
            password: {
              bsonType: "string",
              minLength: 6
            },
            accountType: {
              enum: ["USER", "ADMIN"]
            },
            createdAt: {
              bsonType: "date"
            },
            version: {
              bsonType: "int",
              minimum: 0
            }
          },
          description: "The owner of the board"
        },
        createdAt: {
          bsonType: "date",
          description: "Board creation timestamp"
        },
        version: {
          bsonType: "int",
          minimum: 0
        },
        members: {
          bsonType: "array",
          items: embeddedAccountSchema,
          description: "Embedded account documents"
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
      required: ["content", "creator", "board", "version"],
      properties: {
        content: {
          bsonType: "string",
          minLength: 1
        },
        creator: embeddedAccountSchema,
        board: embeddedBoardSchema,
        createdAt: {
          bsonType: "date",
          description: "Post creation timestamp"
        },
        version: {
          bsonType: "int",
          minimum: 0
        },
        comments: {
          bsonType: "array",
          items: {
            bsonType: "object",
            required: ["_id", "content", "creator", "version"],
            properties: {
              _id: { bsonType: "objectId" },
              content: {
                bsonType: "string",
                minLength: 1
              },
              creator: embeddedAccountSchema,
              createdAt: {
                bsonType: "date",
                description: "Comment creation timestamp"
              },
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
db.posts.createIndex({ "board._id": 1 });
db.posts.createIndex({ "creator._id": 1 });
db.boards.createIndex({ "members._id": 1 });
