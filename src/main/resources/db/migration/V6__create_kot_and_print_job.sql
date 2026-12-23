-- The ticket number is the id. The request key stops a repeated Send from making a second ticket (KOT-09).
CREATE TABLE kot (
    id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id    BIGINT      NOT NULL,
    type        VARCHAR(20) NOT NULL,
    request_key BINARY(16),
    created_by  BIGINT      NOT NULL,
    created_at  DATETIME(6) NOT NULL,
    CONSTRAINT uk_kot_request_key UNIQUE (request_key),
    CONSTRAINT fk_kot_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_kot_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_kot_type CHECK (type IN ('NEW', 'ADDITIONAL', 'CANCELLED'))
);

-- Copied from the order, so a reprint always matches the first print.
CREATE TABLE kot_line (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    kot_id        BIGINT       NOT NULL,
    order_line_id BIGINT       NOT NULL,
    item_name     VARCHAR(100) NOT NULL,
    quantity      INT          NOT NULL,
    notes         VARCHAR(100),
    CONSTRAINT fk_kot_line_kot FOREIGN KEY (kot_id) REFERENCES kot (id),
    CONSTRAINT fk_kot_line_order_line FOREIGN KEY (order_line_id) REFERENCES order_line (id)
);

CREATE TABLE print_job (
    id            BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    printer       VARCHAR(20) NOT NULL,
    document_type VARCHAR(20) NOT NULL,
    heading       VARCHAR(20),
    content       TEXT        NOT NULL,
    status        VARCHAR(20) NOT NULL,
    error         VARCHAR(255),
    order_id      BIGINT      NOT NULL,
    kot_id        BIGINT,
    created_by    BIGINT      NOT NULL,
    created_at    DATETIME(6) NOT NULL,
    finished_at   DATETIME(6),
    CONSTRAINT fk_print_job_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_print_job_kot FOREIGN KEY (kot_id) REFERENCES kot (id),
    CONSTRAINT fk_print_job_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_print_job_printer CHECK (printer IN ('KITCHEN', 'BILL')),
    CONSTRAINT ck_print_job_status CHECK (status IN ('PENDING', 'SENDING', 'PRINTED', 'FAILED')),
    INDEX ix_print_job_status (status, id)
);

ALTER TABLE stock_movement
    ADD COLUMN kot_id BIGINT,
    ADD CONSTRAINT fk_stock_movement_kot FOREIGN KEY (kot_id) REFERENCES kot (id);

-- The food cost is fixed when the line is sent (STK-08). It is NULL before that.
ALTER TABLE order_line
    ADD COLUMN food_cost               DECIMAL(12, 2),
    ADD COLUMN sent_at                 DATETIME(6),
    ADD COLUMN cancelled_at            DATETIME(6),
    ADD COLUMN cancelled_business_date DATE,
    ADD COLUMN cancel_reason           VARCHAR(255),
    ADD COLUMN cancel_approval_id      BIGINT,
    ADD CONSTRAINT fk_order_line_cancel_approval FOREIGN KEY (cancel_approval_id) REFERENCES approval (id),
    ADD INDEX ix_order_line_cancelled (cancelled_business_date);

ALTER TABLE orders
    ADD COLUMN food_cost DECIMAL(12, 2) NOT NULL DEFAULT 0;

-- kot and kot_line are add-only, so nothing more is granted on them.
GRANT UPDATE ON print_job TO '${app_user}'@'${app_host}';
