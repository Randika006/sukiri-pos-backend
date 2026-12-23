INSERT INTO number_counter (name, next_value) VALUES ('TAX_INVOICE', 1);

-- One for each sale (VAT Act, section 20). Every detail is copied, so later changes never alter it (TAX-11).
CREATE TABLE tax_invoice (
    id              BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT         NOT NULL,
    invoice_number  VARCHAR(40)    NOT NULL,
    invoice_date    DATE           NOT NULL,
    supply_date     DATE           NOT NULL,
    seller_tin      VARCHAR(9)     NOT NULL,
    seller_name     VARCHAR(100)   NOT NULL,
    seller_address  VARCHAR(255)   NOT NULL,
    seller_phone    VARCHAR(20),
    buyer_tin       VARCHAR(9),
    buyer_name      VARCHAR(100)   NOT NULL,
    buyer_address   VARCHAR(255)   NOT NULL,
    government_body BOOLEAN        NOT NULL,
    value_of_supply DECIMAL(12, 2) NOT NULL,
    vat_rate        DECIMAL(5, 2)  NOT NULL,
    vat             DECIMAL(12, 2) NOT NULL,
    total           DECIMAL(12, 2) NOT NULL,
    payment_method  VARCHAR(20)    NOT NULL,
    issued_by       BIGINT         NOT NULL,
    issued_at       DATETIME(6)    NOT NULL,
    cancelled_at    DATETIME(6),
    CONSTRAINT uk_tax_invoice_order UNIQUE (order_id),
    CONSTRAINT uk_tax_invoice_number UNIQUE (invoice_number),
    CONSTRAINT fk_tax_invoice_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_tax_invoice_issued_by FOREIGN KEY (issued_by) REFERENCES users (id),
    CONSTRAINT ck_tax_invoice_buyer CHECK (buyer_tin IS NOT NULL OR government_body = TRUE),
    CONSTRAINT ck_tax_invoice_total CHECK (total = value_of_supply + vat)
);

-- An issued invoice can only be marked as cancelled (TAX-10). Nothing else on it can change.
GRANT UPDATE (cancelled_at) ON tax_invoice TO '${app_user}'@'${app_host}';
