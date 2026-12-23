-- Names are unique among active categories and items only, so an old name can be reused.
-- The generated column is NULL for inactive rows, and a unique index ignores NULLs.
CREATE TABLE category (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(100) NOT NULL,
    sort_order  INT          NOT NULL,
    active      BOOLEAN      NOT NULL,
    active_name VARCHAR(100) GENERATED ALWAYS AS (IF(active, name, NULL)) VIRTUAL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    version     BIGINT       NOT NULL,
    CONSTRAINT uk_category_active_name UNIQUE (active_name)
);

CREATE TABLE item (
    id          BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    category_id BIGINT         NOT NULL,
    name        VARCHAR(100)   NOT NULL,
    price       DECIMAL(12, 2) NOT NULL,
    description VARCHAR(500),
    available   BOOLEAN        NOT NULL,
    active      BOOLEAN        NOT NULL,
    active_name VARCHAR(100) GENERATED ALWAYS AS (IF(active, name, NULL)) VIRTUAL,
    created_at  DATETIME(6)    NOT NULL,
    updated_at  DATETIME(6)    NOT NULL,
    version     BIGINT         NOT NULL,
    CONSTRAINT uk_item_active_name UNIQUE (active_name),
    CONSTRAINT fk_item_category FOREIGN KEY (category_id) REFERENCES category (id),
    CONSTRAINT ck_item_price CHECK (price > 0)
);

CREATE TABLE ingredient (
    id              BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(100)   NOT NULL,
    unit            VARCHAR(20)    NOT NULL,
    quantity        DECIMAL(14, 3) NOT NULL,
    low_stock_level DECIMAL(14, 3) NOT NULL,
    avg_unit_cost   DECIMAL(14, 6) NOT NULL,
    active          BOOLEAN        NOT NULL,
    created_at      DATETIME(6)    NOT NULL,
    updated_at      DATETIME(6)    NOT NULL,
    version         BIGINT         NOT NULL,
    CONSTRAINT uk_ingredient_name UNIQUE (name),
    CONSTRAINT ck_ingredient_unit CHECK (unit IN ('GRAM', 'MILLILITRE', 'PIECE')),
    CONSTRAINT ck_ingredient_quantity CHECK (quantity >= 0),
    CONSTRAINT ck_ingredient_low_stock_level CHECK (low_stock_level >= 0),
    CONSTRAINT ck_ingredient_avg_unit_cost CHECK (avg_unit_cost >= 0)
);

CREATE TABLE recipe_line (
    id            BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    item_id       BIGINT         NOT NULL,
    ingredient_id BIGINT         NOT NULL,
    quantity      DECIMAL(14, 3) NOT NULL,
    CONSTRAINT uk_recipe_line UNIQUE (item_id, ingredient_id),
    CONSTRAINT fk_recipe_line_item FOREIGN KEY (item_id) REFERENCES item (id),
    CONSTRAINT fk_recipe_line_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id),
    CONSTRAINT ck_recipe_line_quantity CHECK (quantity > 0)
);

CREATE TABLE delivery (
    id              BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    ingredient_id   BIGINT         NOT NULL,
    quantity        DECIMAL(14, 3) NOT NULL,
    cost_before_vat DECIMAL(12, 2) NOT NULL,
    vat_paid        DECIMAL(12, 2) NOT NULL,
    vat_reclaimable BOOLEAN        NOT NULL,
    business_date   DATE           NOT NULL,
    created_at      DATETIME(6)    NOT NULL,
    CONSTRAINT fk_delivery_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id),
    CONSTRAINT ck_delivery_quantity CHECK (quantity > 0),
    CONSTRAINT ck_delivery_cost CHECK (cost_before_vat >= 0 AND vat_paid >= 0),
    INDEX ix_delivery_business_date (business_date)
);

CREATE TABLE stock_movement (
    id              BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    ingredient_id   BIGINT         NOT NULL,
    type            VARCHAR(20)    NOT NULL,
    quantity_change DECIMAL(14, 3) NOT NULL,
    quantity_after  DECIMAL(14, 3) NOT NULL,
    unit_cost       DECIMAL(14, 6) NOT NULL,
    delivery_id     BIGINT,
    reason          VARCHAR(255),
    request_key     BINARY(16),
    created_at      DATETIME(6)    NOT NULL,
    CONSTRAINT uk_stock_movement_request_key UNIQUE (request_key),
    CONSTRAINT fk_stock_movement_ingredient FOREIGN KEY (ingredient_id) REFERENCES ingredient (id),
    CONSTRAINT fk_stock_movement_delivery FOREIGN KEY (delivery_id) REFERENCES delivery (id),
    CONSTRAINT ck_stock_movement_type CHECK (type IN ('RECEIVED', 'KOT_USAGE', 'WASTAGE', 'ADJUSTMENT')),
    CONSTRAINT ck_stock_movement_quantity_after CHECK (quantity_after >= 0),
    INDEX ix_stock_movement_history (ingredient_id, created_at)
);

-- delivery and stock_movement are add-only, so nothing more is granted on them.
GRANT UPDATE ON category TO '${app_user}'@'${app_host}';
GRANT UPDATE ON item TO '${app_user}'@'${app_host}';
GRANT UPDATE ON ingredient TO '${app_user}'@'${app_host}';
GRANT UPDATE, DELETE ON recipe_line TO '${app_user}'@'${app_host}';
