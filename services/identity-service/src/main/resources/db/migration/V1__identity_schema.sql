CREATE TABLE users (
    id                VARCHAR2(36)  NOT NULL PRIMARY KEY,
    customer_id       VARCHAR2(36)  NOT NULL UNIQUE,
    username          VARCHAR2(64)  NOT NULL UNIQUE,
    password_hash     VARCHAR2(255) NOT NULL,
    totp_secret_enc   VARCHAR2(512) NOT NULL,
    totp_last_step    NUMBER(19)    DEFAULT 0 NOT NULL,
    failed_attempts   NUMBER(10)    DEFAULT 0 NOT NULL,
    locked_until      TIMESTAMP(6) WITH TIME ZONE,
    enabled           BOOLEAN       DEFAULT TRUE NOT NULL,
    created_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

CREATE TABLE mfa_challenges (
    id          VARCHAR2(36) NOT NULL PRIMARY KEY,
    user_id     VARCHAR2(36) NOT NULL REFERENCES users (id),
    expires_at  TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP(6) WITH TIME ZONE
);
CREATE INDEX ix_mfa_challenges_user ON mfa_challenges (user_id);

CREATE TABLE refresh_tokens (
    id                 VARCHAR2(36) NOT NULL PRIMARY KEY,
    session_id         VARCHAR2(36) NOT NULL,
    user_id            VARCHAR2(36) NOT NULL REFERENCES users (id),
    token_hash         VARCHAR2(64) NOT NULL UNIQUE,
    session_started_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    expires_at         TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    rotated_at         TIMESTAMP(6) WITH TIME ZONE,
    revoked_at         TIMESTAMP(6) WITH TIME ZONE
);
CREATE INDEX ix_refresh_tokens_session ON refresh_tokens (session_id);
CREATE INDEX ix_refresh_tokens_user ON refresh_tokens (user_id);

-- Append-only security trail.
CREATE TABLE auth_audit_events (
    id             VARCHAR2(36) NOT NULL PRIMARY KEY,
    user_id        VARCHAR2(36),
    event_type     VARCHAR2(40) NOT NULL,
    correlation_id VARCHAR2(64),
    occurred_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL
);
CREATE INDEX ix_auth_audit_user_time ON auth_audit_events (user_id, occurred_at);
