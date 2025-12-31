-- SNS Cassandra Schema
-- Keyspace is created programmatically by CassandraConnectionManager

-- ==================== ACCOUNTS ====================

-- Primary accounts table (by ID)
CREATE TABLE IF NOT EXISTS accounts (
    id UUID PRIMARY KEY,
    username TEXT,
    email TEXT,
    password TEXT,
    account_type TEXT,
    created_at TIMESTAMP,
    version INT,
    board_ids SET<UUID>,
    post_ids SET<UUID>,
    comment_ids SET<UUID>
);

-- Secondary table for email lookup
CREATE TABLE IF NOT EXISTS accounts_by_email (
    email TEXT PRIMARY KEY,
    id UUID,
    username TEXT,
    password TEXT,
    account_type TEXT,
    created_at TIMESTAMP,
    version INT,
    board_ids SET<UUID>,
    post_ids SET<UUID>,
    comment_ids SET<UUID>
);

-- ==================== BOARDS ====================

-- Primary boards table
CREATE TABLE IF NOT EXISTS boards (
    id UUID PRIMARY KEY,
    name TEXT,
    owner_id UUID,
    owner_username TEXT,
    owner_email TEXT,
    created_at TIMESTAMP,
    version INT
);

-- Board members table (partitioned by board)
CREATE TABLE IF NOT EXISTS board_members (
    board_id UUID,
    account_id UUID,
    account_username TEXT,
    account_email TEXT,
    joined_at TIMESTAMP,
    PRIMARY KEY (board_id, account_id)
);

-- ==================== POSTS ====================

-- Primary posts table (by ID)
CREATE TABLE IF NOT EXISTS posts (
    id UUID PRIMARY KEY,
    content TEXT,
    creator_id UUID,
    creator_username TEXT,
    creator_email TEXT,
    board_id UUID,
    board_name TEXT,
    board_owner_id UUID,
    board_owner_username TEXT,
    board_owner_email TEXT,
    created_at TIMESTAMP,
    version INT
);

-- Posts by board (for getPostsByBoardId)
CREATE TABLE IF NOT EXISTS posts_by_board (
    board_id UUID,
    created_at TIMESTAMP,
    id UUID,
    content TEXT,
    creator_id UUID,
    creator_username TEXT,
    creator_email TEXT,
    board_name TEXT,
    board_owner_id UUID,
    board_owner_username TEXT,
    board_owner_email TEXT,
    version INT,
    PRIMARY KEY (board_id, created_at, id)
) WITH CLUSTERING ORDER BY (created_at DESC, id ASC);

-- Posts by creator (for getPostsByCreatorId)
CREATE TABLE IF NOT EXISTS posts_by_creator (
    creator_id UUID,
    created_at TIMESTAMP,
    id UUID,
    content TEXT,
    creator_username TEXT,
    creator_email TEXT,
    board_id UUID,
    board_name TEXT,
    board_owner_id UUID,
    board_owner_username TEXT,
    board_owner_email TEXT,
    version INT,
    PRIMARY KEY (creator_id, created_at, id)
) WITH CLUSTERING ORDER BY (created_at DESC, id ASC);

-- ==================== COMMENTS ====================

-- Comments partitioned by post
CREATE TABLE IF NOT EXISTS comments (
    post_id UUID,
    created_at TIMESTAMP,
    id UUID,
    content TEXT,
    creator_id UUID,
    creator_username TEXT,
    creator_email TEXT,
    version INT,
    PRIMARY KEY (post_id, created_at, id)
) WITH CLUSTERING ORDER BY (created_at ASC, id ASC);

-- ==================== REACTIONS ====================

-- Reactions on posts
CREATE TABLE IF NOT EXISTS post_reactions (
    post_id UUID,
    account_id UUID,
    account_username TEXT,
    account_email TEXT,
    reaction_type TEXT,
    left_at TIMESTAMP,
    PRIMARY KEY (post_id, account_id)
);

-- Reactions on comments
CREATE TABLE IF NOT EXISTS comment_reactions (
    post_id UUID,
    comment_id UUID,
    account_id UUID,
    account_username TEXT,
    account_email TEXT,
    reaction_type TEXT,
    left_at TIMESTAMP,
    PRIMARY KEY ((post_id, comment_id), account_id)
);
