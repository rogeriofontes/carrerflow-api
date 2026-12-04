CREATE TABLE notifications (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type                VARCHAR(50)  NOT NULL,
    title               VARCHAR(255) NOT NULL,
    message             TEXT         NOT NULL,
    read_at             TIMESTAMP(6),
    create_by           VARCHAR(255) NOT NULL,
    created_date        TIMESTAMP(6) NOT NULL,
    last_modified_by    VARCHAR(255),
    last_modified_date  TIMESTAMP(6),
    status              VARCHAR(255) NOT NULL
);
CREATE INDEX idx_notifications_user_read ON notifications (user_id, read_at);

CREATE TABLE password_reset_tokens (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash          VARCHAR(64)  NOT NULL UNIQUE,
    expires_at          TIMESTAMP(6) NOT NULL,
    used_at             TIMESTAMP(6),
    create_by           VARCHAR(255) NOT NULL,
    created_date        TIMESTAMP(6) NOT NULL,
    last_modified_by    VARCHAR(255),
    last_modified_date  TIMESTAMP(6),
    status              VARCHAR(255) NOT NULL
);
CREATE INDEX idx_password_reset_tokens_user_id ON password_reset_tokens (user_id);
