-- Đăng nhập JWT: khóa tài khoản và refresh token.

-- Tài khoản bị khóa không đăng nhập hay làm mới token được
ALTER TABLE users
    ADD COLUMN active boolean NOT NULL DEFAULT true;

-- Chỉ lưu SHA-256 (hex) của refresh token, không lưu token gốc.
-- Mỗi lần làm mới, token cũ bị thu hồi (revoked_at) và cấp token mới.
CREATE TABLE refresh_tokens (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id     bigint      NOT NULL,
    token_hash  varchar(64) NOT NULL,
    expires_at  timestamptz NOT NULL,
    revoked_at  timestamptz,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
