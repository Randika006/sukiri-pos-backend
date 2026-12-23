-- Numbers without gaps: the row is locked until the transaction that uses the number commits.
CREATE TABLE number_counter (
    name       VARCHAR(20) NOT NULL PRIMARY KEY,
    next_value BIGINT      NOT NULL
);

INSERT INTO number_counter (name, next_value) VALUES ('BILL', 1);

CREATE TABLE bill (
    id               BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id         BIGINT      NOT NULL,
    bill_number      BIGINT      NOT NULL,
    printed_revision INT,
    paid_printed_at  DATETIME(6),
    created_at       DATETIME(6) NOT NULL,
    CONSTRAINT uk_bill_order UNIQUE (order_id),
    CONSTRAINT uk_bill_number UNIQUE (bill_number),
    CONSTRAINT fk_bill_order FOREIGN KEY (order_id) REFERENCES orders (id)
);

CREATE TABLE payment (
    id             BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id       BIGINT         NOT NULL,
    shift_id       BIGINT         NOT NULL,
    method         VARCHAR(20)    NOT NULL,
    amount         DECIMAL(12, 2) NOT NULL,
    cash_received  DECIMAL(12, 2),
    change_given   DECIMAL(12, 2),
    card_reference VARCHAR(50),
    request_key    BINARY(16)     NOT NULL,
    received_by    BIGINT         NOT NULL,
    paid_at        DATETIME(6)    NOT NULL,
    CONSTRAINT uk_payment_order UNIQUE (order_id),
    CONSTRAINT uk_payment_request_key UNIQUE (request_key),
    CONSTRAINT fk_payment_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_payment_shift FOREIGN KEY (shift_id) REFERENCES cash_shift (id),
    CONSTRAINT fk_payment_received_by FOREIGN KEY (received_by) REFERENCES users (id),
    CONSTRAINT ck_payment_amount CHECK (amount >= 0),
    CONSTRAINT ck_payment_method CHECK (
        (method = 'CASH' AND cash_received >= amount AND change_given = cash_received - amount
            AND card_reference IS NULL)
        OR (method = 'CARD' AND cash_received IS NULL AND change_given IS NULL))
);

-- The business date is the day of payment (PAY-05). Both are NULL until then.
ALTER TABLE orders
    ADD COLUMN paid_at       DATETIME(6),
    ADD COLUMN business_date DATE,
    ADD CONSTRAINT ck_orders_paid CHECK (status NOT IN ('PAID', 'VOIDED')
        OR (paid_at IS NOT NULL AND business_date IS NOT NULL)),
    ADD INDEX ix_orders_business_date (business_date, status);

-- payment is add-only, so nothing more is granted on it.
GRANT UPDATE ON number_counter TO '${app_user}'@'${app_host}';
GRANT UPDATE ON bill TO '${app_user}'@'${app_host}';
