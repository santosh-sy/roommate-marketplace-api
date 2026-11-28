-- Additive migration: approved university domains and password reset tokens.
-- Do not run without explicit approval.
-- Usage: psql -d <db> -v ON_ERROR_STOP=1 -v expected_database=<db> -f <this file>
\if :{?expected_database}
\else
\echo 'expected_database is required'
\quit 3
\endif
SELECT 1 / (current_database() = :'expected_database')::integer;
BEGIN;
CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id          BIGSERIAL PRIMARY KEY,
    created_at  TIMESTAMP NOT NULL,
    updated_at  TIMESTAMP NOT NULL,
    user_id     BIGINT NOT NULL,
    token_hash  VARCHAR(100) NOT NULL,
    expires_at  TIMESTAMP NOT NULL,
    used_at     TIMESTAMP,
    CONSTRAINT uk_password_reset_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_password_reset_tokens_user FOREIGN KEY (user_id) REFERENCES users (id)
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_password_reset_token_hash ON password_reset_tokens (token_hash);
CREATE INDEX IF NOT EXISTS idx_password_reset_user_id ON password_reset_tokens (user_id);

CREATE TABLE IF NOT EXISTS university_domains (
    id               BIGSERIAL PRIMARY KEY,
    created_at       TIMESTAMP NOT NULL,
    updated_at       TIMESTAMP NOT NULL,
    domain           VARCHAR(255) NOT NULL,
    university_name  VARCHAR(160) NOT NULL,
    active           BOOLEAN NOT NULL,
    CONSTRAINT uk_university_domains_domain UNIQUE (domain)
);
INSERT INTO university_domains (created_at, updated_at, domain, university_name, active)
SELECT now(), now(), 'osu.edu', 'The Ohio State University', TRUE
WHERE NOT EXISTS (SELECT 1 FROM university_domains WHERE domain = 'osu.edu');
COMMIT;
