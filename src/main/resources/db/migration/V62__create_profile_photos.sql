CREATE TABLE profile_photos (
    user_id      UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    content_type VARCHAR(20) NOT NULL,
    content      BYTEA       NOT NULL
);
