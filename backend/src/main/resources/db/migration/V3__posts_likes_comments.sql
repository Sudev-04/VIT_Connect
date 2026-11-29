-- V3: the feed. A post is either a GENERAL update or a TEAM_REQUEST ("need 2 Android devs for a hackathon").

CREATE TABLE posts (
    id               BIGSERIAL PRIMARY KEY,
    author_id        BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type             VARCHAR(20)   NOT NULL CHECK (type IN ('GENERAL', 'TEAM_REQUEST')),
    content          VARCHAR(2000) NOT NULL,
    -- Team-finder fields, used only by TEAM_REQUEST posts
    title            VARCHAR(120),
    event_name       VARCHAR(120),
    team_size_needed INTEGER CHECK (team_size_needed BETWEEN 1 AND 20),
    team_status      VARCHAR(10) CHECK (team_status IN ('OPEN', 'CLOSED')),
    -- Counters kept on the post so the feed never has to COUNT(*) likes/comments for every post it shows.
    -- They are changed with atomic "SET like_count = like_count + 1" updates, so concurrent likes are never lost.
    like_count       INTEGER       NOT NULL DEFAULT 0 CHECK (like_count >= 0),
    comment_count    INTEGER       NOT NULL DEFAULT 0 CHECK (comment_count >= 0),
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CHECK (type = 'GENERAL' OR (title IS NOT NULL AND team_size_needed IS NOT NULL AND team_status IS NOT NULL))
);

-- Skills a post is about (for team requests: the skills the team needs).
CREATE TABLE post_skills (
    post_id  BIGINT NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    skill_id BIGINT NOT NULL REFERENCES skills (id) ON DELETE CASCADE,
    PRIMARY KEY (post_id, skill_id)
);

-- One row per (post, user) like. The primary key makes liking idempotent: liking twice can't count twice.
CREATE TABLE post_likes (
    post_id    BIGINT      NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    user_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (post_id, user_id)
);

CREATE TABLE comments (
    id         BIGSERIAL PRIMARY KEY,
    post_id    BIGINT        NOT NULL REFERENCES posts (id) ON DELETE CASCADE,
    author_id  BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    content    VARCHAR(1000) NOT NULL,
    created_at TIMESTAMPTZ   NOT NULL DEFAULT now()
);
