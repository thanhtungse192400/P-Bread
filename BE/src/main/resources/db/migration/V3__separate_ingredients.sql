-- =====================================================================
-- Flyway V3: Separate Ingredients from Menu Products
-- Dedicated ingredients & ingredient_movements tables (100% UUIDv7)
-- =====================================================================

CREATE TABLE ingredients (
    id                  UUID           PRIMARY KEY DEFAULT generate_uuidv7(),
    category_id         UUID           NOT NULL REFERENCES categories (id) ON DELETE RESTRICT,
    name                TEXT           NOT NULL CHECK (LENGTH(name) BETWEEN 1 AND 150),
    unit                TEXT           NOT NULL CHECK (LENGTH(unit) BETWEEN 1 AND 30),
    current_qty         NUMERIC(12, 3) NOT NULL DEFAULT 0 CHECK (current_qty >= 0),
    total_imported_qty  NUMERIC(12, 3) NOT NULL DEFAULT 0 CHECK (total_imported_qty >= 0),
    total_used_qty      NUMERIC(12, 3) NOT NULL DEFAULT 0 CHECK (total_used_qty >= 0),
    total_spent_amount  NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (total_spent_amount >= 0),
    last_unit_cost      NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (last_unit_cost >= 0),
    low_stock_threshold NUMERIC(12, 3) NOT NULL DEFAULT 0 CHECK (low_stock_threshold >= 0),
    is_active           BOOLEAN        NOT NULL DEFAULT TRUE,
    version             BIGINT         NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_ingredients_name_unit_lower ON ingredients (LOWER(name), LOWER(unit));
CREATE INDEX idx_ingredients_category_id ON ingredients (category_id);
CREATE INDEX idx_ingredients_active_low_stock ON ingredients (current_qty) WHERE is_active = TRUE;

CREATE TABLE ingredient_movements (
    id             UUID           PRIMARY KEY DEFAULT generate_uuidv7(),
    ingredient_id  UUID           NOT NULL REFERENCES ingredients (id) ON DELETE RESTRICT,
    movement_type  TEXT           NOT NULL CHECK (movement_type IN ('IMPORT', 'USAGE', 'STOCK_COUNT', 'WASTE')),
    quantity_delta NUMERIC(12, 3) NOT NULL,
    qty_after      NUMERIC(12, 3) NOT NULL CHECK (qty_after >= 0),
    total_cost     NUMERIC(14, 2) CHECK (total_cost IS NULL OR total_cost >= 0),
    unit_cost      NUMERIC(14, 2) CHECK (unit_cost IS NULL OR unit_cost >= 0),
    ref_ledger_id  UUID           REFERENCES ledger_transactions (id) ON DELETE RESTRICT,
    note           TEXT           CHECK (note IS NULL OR LENGTH(note) <= 300),
    created_by     UUID           NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ing_movements_ing_created ON ingredient_movements (ingredient_id, created_at DESC);
CREATE INDEX idx_ing_movements_ref_ledger ON ingredient_movements (ref_ledger_id) WHERE ref_ledger_id IS NOT NULL;
CREATE INDEX idx_ing_movements_created_by ON ingredient_movements (created_by);

-- Migrate any existing INGREDIENT rows from products into ingredients
INSERT INTO ingredients (
    category_id, name, unit, current_qty, total_imported_qty,
    total_used_qty, total_spent_amount, last_unit_cost, low_stock_threshold,
    is_active, created_at, updated_at
)
SELECT
    category_id,
    name,
    unit,
    stock_qty,
    imported_qty,
    GREATEST(0, imported_qty - stock_qty),
    0.00,
    cost_price,
    low_stock_threshold,
    (status <> 'INACTIVE'),
    created_at,
    updated_at
FROM products
WHERE product_kind = 'INGREDIENT'
ON CONFLICT DO NOTHING;

-- Remove migrated INGREDIENT rows that have no order_items or inventory_movements references
DELETE FROM products p
WHERE p.product_kind = 'INGREDIENT'
  AND NOT EXISTS (SELECT 1 FROM order_items oi WHERE oi.product_id = p.id)
  AND NOT EXISTS (SELECT 1 FROM inventory_movements im WHERE im.product_id = p.id);
