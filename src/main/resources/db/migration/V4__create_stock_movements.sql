-- Append-only history of stock changes. Rows are never updated.
CREATE TABLE stock_movements (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id    BIGINT       NOT NULL REFERENCES products (id) ON DELETE CASCADE,
    type          VARCHAR(3)   NOT NULL,
    quantity      INT          NOT NULL,
    -- Product stock right after this movement, so the history reads like a bank statement.
    balance_after INT          NOT NULL,
    note          VARCHAR(500),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT ck_stock_movements_type CHECK (type IN ('IN', 'OUT')),
    CONSTRAINT ck_stock_movements_quantity CHECK (quantity > 0),
    CONSTRAINT ck_stock_movements_balance CHECK (balance_after >= 0)
);

-- History is read per product, newest first.
CREATE INDEX idx_stock_movements_product_created ON stock_movements (product_id, created_at DESC);
