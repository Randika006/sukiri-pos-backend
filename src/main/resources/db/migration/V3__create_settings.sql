-- Holds exactly one row. only_row has a single allowed value and is unique, so a second row is refused.
CREATE TABLE settings (
    id                            BIGINT        NOT NULL AUTO_INCREMENT PRIMARY KEY,
    only_row                      BOOLEAN       NOT NULL DEFAULT TRUE,
    business_name                 VARCHAR(100)  NOT NULL,
    address                       VARCHAR(255),
    phone                         VARCHAR(20),
    receipt_footer                VARCHAR(255),
    tin                           VARCHAR(9),
    service_charge_rate           DECIMAL(5, 2) NOT NULL,
    service_charge_on_dine_in     BOOLEAN       NOT NULL,
    service_charge_on_takeaway    BOOLEAN       NOT NULL,
    vat_registered                BOOLEAN       NOT NULL,
    vat_rate                      DECIMAL(5, 2) NOT NULL,
    prices_include_service_charge BOOLEAN       NOT NULL,
    prices_include_vat            BOOLEAN       NOT NULL,
    cashier_discount_limit        DECIMAL(5, 2) NOT NULL,
    sscl_registered               BOOLEAN       NOT NULL,
    sscl_rate                     DECIMAL(5, 2) NOT NULL,
    sscl_liable_share             DECIMAL(5, 2) NOT NULL,
    created_at                    DATETIME(6)   NOT NULL,
    updated_at                    DATETIME(6)   NOT NULL,
    version                       BIGINT        NOT NULL,
    CONSTRAINT uk_settings_only_row UNIQUE (only_row),
    CONSTRAINT ck_settings_only_row CHECK (only_row = TRUE),
    CONSTRAINT ck_settings_service_charge_rate CHECK (service_charge_rate BETWEEN 0 AND 100),
    CONSTRAINT ck_settings_vat_rate CHECK (vat_rate BETWEEN 0 AND 100),
    CONSTRAINT ck_settings_cashier_discount_limit CHECK (cashier_discount_limit BETWEEN 0 AND 100),
    CONSTRAINT ck_settings_sscl_rate CHECK (sscl_rate BETWEEN 0 AND 100),
    CONSTRAINT ck_settings_sscl_liable_share CHECK (sscl_liable_share BETWEEN 0 AND 100)
);

-- The starting values in spec section 13.1
INSERT INTO settings (business_name, receipt_footer, service_charge_rate, service_charge_on_dine_in,
                      service_charge_on_takeaway, vat_registered, vat_rate, prices_include_service_charge,
                      prices_include_vat, cashier_discount_limit, sscl_registered, sscl_rate, sscl_liable_share,
                      created_at, updated_at, version)
VALUES ('Sukiri Hotel', 'Thank you! Come again.', 10.00, TRUE, FALSE, TRUE, 18.00, FALSE, FALSE, 10.00, FALSE, 2.50,
        100.00, UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 0);

GRANT UPDATE ON settings TO '${app_user}'@'${app_host}';
