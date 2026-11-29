-- V5: real-time chat (1:1 and group) and notifications.

CREATE TABLE conversations (
    id              BIGSERIAL PRIMARY KEY,
    type            VARCHAR(10)  NOT NULL CHECK (type IN ('DIRECT', 'GROUP')),
    title           VARCHAR(100),                       -- groups only
    -- For DIRECT chats: "<smaller user id>:<larger user id>". UNIQUE, so two students can never end up
    -- with two separate 1:1 conversations, even if both open the chat at the same moment.
    direct_key      VARCHAR(50)  UNIQUE,
    created_by      BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_message_at TIMESTAMPTZ,
    CHECK ((type = 'DIRECT' AND direct_key IS NOT NULL) OR (type = 'GROUP' AND title IS NOT NULL))
);

CREATE TABLE conversation_members (
    conversation_id      BIGINT      NOT NULL REFERENCES conversations (id) ON DELETE CASCADE,
    user_id              BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    joined_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_read_message_id BIGINT,                         -- everything after this is "unread"
    PRIMARY KEY (conversation_id, user_id)
);
CREATE INDEX idx_conversation_members_user ON conversation_members (user_id);

CREATE TABLE messages (
    id              BIGSERIAL PRIMARY KEY,
    conversation_id BIGINT        NOT NULL REFERENCES conversations (id) ON DELETE CASCADE,
    sender_id       BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    content         VARCHAR(2000) NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now()
);
-- Chat history is read newest-first per conversation, and paged by message id.
CREATE INDEX idx_messages_conversation ON messages (conversation_id, id DESC);

CREATE TABLE notifications (
    id            BIGSERIAL PRIMARY KEY,
    recipient_id  BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type          VARCHAR(30)  NOT NULL
                  CHECK (type IN ('CONNECTION_REQUEST', 'CONNECTION_ACCEPTED', 'POST_LIKED', 'POST_COMMENTED')),
    actor_id      BIGINT REFERENCES users (id) ON DELETE CASCADE,   -- who did it
    post_id       BIGINT REFERENCES posts (id) ON DELETE CASCADE,
    connection_id BIGINT,                                            -- no FK: declined requests are deleted
    message       VARCHAR(255) NOT NULL,
    read_at       TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_recipient ON notifications (recipient_id, id DESC);
-- Partial index: the unread badge only ever counts unread rows, so only those are indexed.
CREATE INDEX idx_notifications_unread ON notifications (recipient_id) WHERE read_at IS NULL;
