-- An order is voided at most once (VOID-11). The refund comes out of the shift of the user who voids it (SHF-04).
CREATE TABLE order_void (
    id            BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id      BIGINT         NOT NULL,
    shift_id      BIGINT         NOT NULL,
    reason        VARCHAR(255)   NOT NULL,
    refund_amount DECIMAL(12, 2) NOT NULL,
    refund_method VARCHAR(20)    NOT NULL,
    request_key   BINARY(16)     NOT NULL,
    approval_id   BIGINT         NOT NULL,
    voided_by     BIGINT         NOT NULL,
    business_date DATE           NOT NULL,
    voided_at     DATETIME(6)    NOT NULL,
    CONSTRAINT uk_order_void_order UNIQUE (order_id),
    CONSTRAINT uk_order_void_request_key UNIQUE (request_key),
    CONSTRAINT fk_order_void_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_order_void_shift FOREIGN KEY (shift_id) REFERENCES cash_shift (id),
    CONSTRAINT fk_order_void_approval FOREIGN KEY (approval_id) REFERENCES approval (id),
    CONSTRAINT fk_order_void_voided_by FOREIGN KEY (voided_by) REFERENCES users (id),
    CONSTRAINT ck_order_void_method CHECK (refund_method IN ('CASH', 'CARD')),
    CONSTRAINT ck_order_void_amount CHECK (refund_amount >= 0),
    INDEX ix_order_void_business_date (business_date)
);

-- order_void is add-only, so nothing more is granted on it.
