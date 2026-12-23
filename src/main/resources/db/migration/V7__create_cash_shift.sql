-- open_user_id is NULL once a shift is closed, and a unique index ignores NULLs, so each user has one open shift.
CREATE TABLE cash_shift (
    id                BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id           BIGINT         NOT NULL,
    opening_float     DECIMAL(12, 2) NOT NULL,
    opened_at         DATETIME(6)    NOT NULL,
    business_date     DATE           NOT NULL,
    counted_cash      DECIMAL(12, 2),
    expected_cash     DECIMAL(12, 2),
    difference_reason VARCHAR(255),
    closed_by         BIGINT,
    closed_at         DATETIME(6),
    open_user_id      BIGINT GENERATED ALWAYS AS (IF(closed_at IS NULL, user_id, NULL)) VIRTUAL,
    created_at        DATETIME(6)    NOT NULL,
    updated_at        DATETIME(6)    NOT NULL,
    version           BIGINT         NOT NULL,
    CONSTRAINT uk_cash_shift_open_user UNIQUE (open_user_id),
    CONSTRAINT fk_cash_shift_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_cash_shift_closed_by FOREIGN KEY (closed_by) REFERENCES users (id),
    CONSTRAINT ck_cash_shift_opening_float CHECK (opening_float >= 0),
    CONSTRAINT ck_cash_shift_counted_cash CHECK (counted_cash >= 0),
    CONSTRAINT ck_cash_shift_count CHECK ((counted_cash IS NULL) = (expected_cash IS NULL)),
    -- A difference needs a reason (SHF-06).
    CONSTRAINT ck_cash_shift_closed CHECK (closed_at IS NULL OR (counted_cash IS NOT NULL AND closed_by IS NOT NULL
        AND (counted_cash = expected_cash OR difference_reason IS NOT NULL))),
    INDEX ix_cash_shift_business_date (business_date)
);

CREATE TABLE cash_movement (
    id          BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    shift_id    BIGINT         NOT NULL,
    type        VARCHAR(20)    NOT NULL,
    amount      DECIMAL(12, 2) NOT NULL,
    reason      VARCHAR(255)   NOT NULL,
    request_key BINARY(16)     NOT NULL,
    created_by  BIGINT         NOT NULL,
    created_at  DATETIME(6)    NOT NULL,
    CONSTRAINT uk_cash_movement_request_key UNIQUE (request_key),
    CONSTRAINT fk_cash_movement_shift FOREIGN KEY (shift_id) REFERENCES cash_shift (id),
    CONSTRAINT fk_cash_movement_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_cash_movement_type CHECK (type IN ('IN', 'OUT')),
    CONSTRAINT ck_cash_movement_amount CHECK (amount > 0)
);

-- A shift report belongs to a shift, not to an order.
ALTER TABLE print_job
    MODIFY COLUMN order_id BIGINT,
    ADD COLUMN shift_id BIGINT,
    ADD CONSTRAINT fk_print_job_shift FOREIGN KEY (shift_id) REFERENCES cash_shift (id);

-- cash_movement is add-only, so nothing more is granted on it.
GRANT UPDATE ON cash_shift TO '${app_user}'@'${app_host}';
