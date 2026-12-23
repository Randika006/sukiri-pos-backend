CREATE TABLE users (
    id                   BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username             VARCHAR(50)  NOT NULL,
    full_name            VARCHAR(100) NOT NULL,
    password_hash        VARCHAR(100) NOT NULL,
    role                 VARCHAR(20)  NOT NULL,
    active               BOOLEAN      NOT NULL,
    must_change_password BOOLEAN      NOT NULL,
    created_at           DATETIME(6)  NOT NULL,
    updated_at           DATETIME(6)  NOT NULL,
    version              BIGINT       NOT NULL,
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'CASHIER'))
);

-- One row per login. Only a hash of the token is kept, so a copy of the table cannot be used to log in.
CREATE TABLE refresh_token (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT      NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6),
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX ix_refresh_token_expires_at (expires_at)
);

-- The orders feature adds order_id.
CREATE TABLE approval (
    id           BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    action       VARCHAR(40)  NOT NULL,
    requested_by BIGINT       NOT NULL,
    approved_by  BIGINT       NOT NULL,
    reason       VARCHAR(255) NOT NULL,
    created_at   DATETIME(6)  NOT NULL,
    CONSTRAINT fk_approval_requested_by FOREIGN KEY (requested_by) REFERENCES users (id),
    CONSTRAINT fk_approval_approved_by FOREIGN KEY (approved_by) REFERENCES users (id)
);

CREATE TABLE audit_log (
    id           BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id      BIGINT      NOT NULL,
    action       VARCHAR(40) NOT NULL,
    entity_type  VARCHAR(40) NOT NULL,
    entity_id    BIGINT      NOT NULL,
    before_value TEXT,
    after_value  TEXT,
    created_at   DATETIME(6) NOT NULL,
    CONSTRAINT fk_audit_log_user FOREIGN KEY (user_id) REFERENCES users (id),
    INDEX ix_audit_log_entity (entity_type, entity_id, created_at)
);

-- NULL only for changes made before logins existed.
ALTER TABLE delivery
    ADD COLUMN created_by BIGINT,
    ADD CONSTRAINT fk_delivery_created_by FOREIGN KEY (created_by) REFERENCES users (id);
ALTER TABLE stock_movement
    ADD COLUMN created_by BIGINT,
    ADD CONSTRAINT fk_stock_movement_created_by FOREIGN KEY (created_by) REFERENCES users (id);

-- approval and audit_log are add-only, so nothing more is granted on them.
GRANT UPDATE ON users TO '${app_user}'@'${app_host}';
GRANT UPDATE, DELETE ON refresh_token TO '${app_user}'@'${app_host}';
