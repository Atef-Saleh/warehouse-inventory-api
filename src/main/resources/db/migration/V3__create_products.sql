CREATE TABLE products (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    warehouse_id BIGINT        NOT NULL REFERENCES warehouses (id) ON DELETE CASCADE,
    sku          VARCHAR(50)   NOT NULL,
    name         VARCHAR(150)  NOT NULL,
    description  TEXT,
    category     VARCHAR(20)   NOT NULL,
    -- Current stock. Changed only through stock movements; the CHECK is the last line of defence.
    quantity     INT           NOT NULL DEFAULT 0,
    -- At or below this level the product counts as "low stock".
    min_quantity INT           NOT NULL DEFAULT 0,
    unit_price   NUMERIC(12, 2) NOT NULL,
    -- Optimistic locking: incremented on every update, see Product#version.
    version      BIGINT        NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT uk_products_warehouse_sku UNIQUE (warehouse_id, sku),
    CONSTRAINT ck_products_category CHECK (category IN ('ELECTRONICS', 'FOOD', 'CLOTHING', 'TOOLS', 'OTHER')),
    CONSTRAINT ck_products_quantity CHECK (quantity >= 0),
    CONSTRAINT ck_products_min_quantity CHECK (min_quantity >= 0),
    CONSTRAINT ck_products_unit_price CHECK (unit_price >= 0)
);

-- uk_products_warehouse_sku already indexes (warehouse_id, sku), which also serves "products of warehouse X".
CREATE INDEX idx_products_warehouse_category ON products (warehouse_id, category);
