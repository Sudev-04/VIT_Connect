-- V4: indexes added after measuring the real queries on campus-scale data (60k students, 200k posts).
-- Each index lists the benchmark queries it speeds up; see backend/perf/ and docs/query-optimisation.md.
-- Primary keys and unique constraints already have indexes, so only the missing access paths are added.

-- Fuzzy name search: LIKE '%priya%' can't use a normal B-tree index (the % at the start).
-- A trigram (pg_trgm) GIN index can. pg_trgm ships with PostgreSQL and is a trusted extension.
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE INDEX idx_users_name_trgm ON users USING gin (lower(full_name) gin_trgm_ops);       -- S4

-- "Who has skill X?" The primary key (user_id, skill_id) only helps when user_id is known.
CREATE INDEX idx_user_skills_skill ON user_skills (skill_id);                              -- S1, S2, S3

-- The feed is always "newest first", so an index in that exact order lets PostgreSQL read
-- just the 21 rows it needs instead of sorting every post. Also serves cursor pagination.
CREATE INDEX idx_posts_created ON posts (created_at DESC, id DESC);                       -- F1-F4, T1

-- A student's own posts, newest first (profile page and "my connections" feed).
CREATE INDEX idx_posts_author_created ON posts (author_id, created_at DESC, id DESC);      -- P1, N3

-- "Team requests needing skill X".
CREATE INDEX idx_post_skills_skill ON post_skills (skill_id);                              -- T1

-- Comments of one post, oldest first.
CREATE INDEX idx_comments_post_created ON comments (post_id, created_at, id);              -- C1

-- Incoming/outgoing requests and the "my connections" sub-queries.
CREATE INDEX idx_connections_addressee ON connections (addressee_id, status);              -- N1, N2, N3
CREATE INDEX idx_connections_requester ON connections (requester_id, status);              -- N2, N3
