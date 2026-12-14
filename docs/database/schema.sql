-- CampusShare Reference Relational Schema (SQLite / PostgreSQL compatible)
-- Dùng để đối chiếu ERD và báo cáo thiết kế dữ liệu song song với Cloud Firestore (Phương án B).

CREATE TABLE IF NOT EXISTS users (
    user_id TEXT PRIMARY KEY NOT NULL,
    full_name TEXT NOT NULL,
    student_id TEXT UNIQUE,
    class_name TEXT,
    email TEXT NOT NULL UNIQUE,
    phone TEXT,
    zalo_phone TEXT,
    avatar_uri TEXT,
    green_points INTEGER NOT NULL DEFAULT 50,
    role TEXT NOT NULL DEFAULT 'STUDENT' CHECK (role IN ('STUDENT', 'ADMIN')),
    is_locked INTEGER NOT NULL DEFAULT 0 CHECK (is_locked IN (0, 1)),
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS categories (
    category_id TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL,
    description TEXT,
    is_active INTEGER NOT NULL DEFAULT 1 CHECK (is_active IN (0, 1))
);

CREATE TABLE IF NOT EXISTS posts (
    post_id TEXT PRIMARY KEY NOT NULL,
    owner_id TEXT NOT NULL,
    category_id TEXT NOT NULL,
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    condition_percent INTEGER NOT NULL CHECK (condition_percent BETWEEN 0 AND 100),
    pickup_location TEXT NOT NULL,
    exchange_note TEXT,
    post_type TEXT NOT NULL CHECK (post_type IN ('GIVE_AWAY', 'EXCHANGE')),
    post_status TEXT NOT NULL CHECK (post_status IN ('PENDING', 'AVAILABLE', 'TAKEN', 'EXCHANGED', 'HIDDEN')),
    hidden_by TEXT CHECK (hidden_by IS NULL OR hidden_by IN ('OWNER', 'ADMIN')),
    hidden_from_status TEXT CHECK (hidden_from_status IS NULL OR hidden_from_status IN ('PENDING', 'AVAILABLE')),
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    FOREIGN KEY (owner_id) REFERENCES users(user_id) ON DELETE RESTRICT,
    FOREIGN KEY (category_id) REFERENCES categories(category_id) ON DELETE RESTRICT
);

CREATE TABLE IF NOT EXISTS post_images (
    image_id TEXT PRIMARY KEY NOT NULL,
    post_id TEXT NOT NULL,
    image_uri TEXT NOT NULL,
    sort_order INTEGER NOT NULL CHECK (sort_order BETWEEN 0 AND 2),
    UNIQUE (post_id, sort_order),
    FOREIGN KEY (post_id) REFERENCES posts(post_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS requests (
    request_id TEXT PRIMARY KEY NOT NULL,
    post_id TEXT NOT NULL,
    requester_id TEXT NOT NULL,
    message TEXT NOT NULL CHECK (length(trim(message)) BETWEEN 1 AND 200),
    request_status TEXT NOT NULL DEFAULT 'PENDING' CHECK (request_status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELLED')),
    reject_reason TEXT,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    FOREIGN KEY (post_id) REFERENCES posts(post_id) ON DELETE RESTRICT,
    FOREIGN KEY (requester_id) REFERENCES users(user_id) ON DELETE RESTRICT
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_one_accepted_request
    ON requests(post_id)
    WHERE request_status = 'ACCEPTED';

CREATE TABLE IF NOT EXISTS favorites (
    user_id TEXT NOT NULL,
    post_id TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    PRIMARY KEY (user_id, post_id),
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE CASCADE,
    FOREIGN KEY (post_id) REFERENCES posts(post_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS green_point_transactions (
    transaction_id TEXT PRIMARY KEY NOT NULL,
    user_id TEXT NOT NULL,
    post_id TEXT,
    points INTEGER NOT NULL,
    reason TEXT NOT NULL,
    event_key TEXT NOT NULL UNIQUE,
    created_at INTEGER NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(user_id) ON DELETE RESTRICT,
    FOREIGN KEY (post_id) REFERENCES posts(post_id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_posts_owner ON posts(owner_id);
CREATE INDEX IF NOT EXISTS idx_posts_category_status ON posts(category_id, post_status);
CREATE INDEX IF NOT EXISTS idx_posts_status_created ON posts(post_status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_requests_post_status ON requests(post_id, request_status);
CREATE INDEX IF NOT EXISTS idx_requests_requester ON requests(requester_id);
CREATE INDEX IF NOT EXISTS idx_favorites_post ON favorites(post_id);
CREATE INDEX IF NOT EXISTS idx_green_points_user ON green_point_transactions(user_id);
