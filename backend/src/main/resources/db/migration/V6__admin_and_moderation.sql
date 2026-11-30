-- V6: admin role, account bans and an audit log of moderation actions.

ALTER TABLE users
    ADD COLUMN role      VARCHAR(20) NOT NULL DEFAULT 'STUDENT' CHECK (role IN ('STUDENT', 'ADMIN')),
    ADD COLUMN banned_at TIMESTAMPTZ;                      -- NULL = active account

-- Every admin action (ban, unban, delete) is recorded here, so moderation is accountable.
CREATE TABLE admin_actions (
    id          BIGSERIAL PRIMARY KEY,
    admin_id    BIGINT REFERENCES users (id) ON DELETE SET NULL,
    admin_email VARCHAR(255) NOT NULL,                     -- kept even if the admin account is deleted later
    action      VARCHAR(30)  NOT NULL,
    target_type VARCHAR(20)  NOT NULL,
    target_id   BIGINT       NOT NULL,
    summary     VARCHAR(300) NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- The admin screen lists the newest actions first.
CREATE INDEX idx_admin_actions_newest ON admin_actions (id DESC);
