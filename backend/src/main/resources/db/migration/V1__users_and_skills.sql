-- V1: students and their skills.
-- Flyway runs each V<n>__*.sql file once, in order, and records it in flyway_schema_history.

CREATE TABLE users (
    id              BIGSERIAL PRIMARY KEY,
    email           VARCHAR(255) NOT NULL UNIQUE,      -- always stored lowercase
    password_hash   VARCHAR(100) NOT NULL,             -- BCrypt hash, never the raw password
    full_name       VARCHAR(100) NOT NULL,
    campus          VARCHAR(20)  NOT NULL
                    CHECK (campus IN ('VELLORE', 'CHENNAI', 'AP', 'BHOPAL')),
    branch          VARCHAR(100),
    graduation_year INTEGER CHECK (graduation_year BETWEEN 2000 AND 2100),
    bio             VARCHAR(500),
    github_url      VARCHAR(255),
    linkedin_url    VARCHAR(255),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE skills (
    id   BIGSERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE                   -- normalised: trimmed + lowercase
);

-- Many-to-many join table. The composite primary key (user_id, skill_id)
-- also prevents the same skill being added twice to one user.
CREATE TABLE user_skills (
    user_id  BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    skill_id BIGINT NOT NULL REFERENCES skills (id) ON DELETE CASCADE,
    PRIMARY KEY (user_id, skill_id)
);
