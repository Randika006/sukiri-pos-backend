-- The phone is stored in one form, such as +94771234567, so the same number cannot be saved twice.
CREATE TABLE customer (
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    phone      VARCHAR(16)  NOT NULL,
    email      VARCHAR(254),
    address    VARCHAR(255),
    tin        VARCHAR(9),
    notes      VARCHAR(500),
    active     BOOLEAN      NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    version    BIGINT       NOT NULL,
    CONSTRAINT uk_customer_phone UNIQUE (phone)
);

GRANT UPDATE ON customer TO '${app_user}'@'${app_host}';
