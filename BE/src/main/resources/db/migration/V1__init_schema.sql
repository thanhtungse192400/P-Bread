-- =====================================================================
-- P-Bread Physical Schema (PostgreSQL 16) — Flyway V1__init_schema.sql
-- 100% UUIDv7 Primary Keys | Roles: ADMIN / USER | Payment Idempotency
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- RFC 9562 UUIDv7 generator for PostgreSQL 16
CREATE OR REPLACE FUNCTION generate_uuidv7() RETURNS UUID
AS $$
DECLARE
    unix_ts_ms BYTEA;
    uuid_bytes BYTEA;
BEGIN
    unix_ts_ms := SUBSTRING(int8send(FLOOR(EXTRACT(EPOCH FROM clock_timestamp()) * 1000)::BIGINT) FROM 3);
    uuid_bytes := unix_ts_ms || gen_random_bytes(10);
    uuid_bytes := set_byte(uuid_bytes, 6, (get_byte(uuid_bytes, 6) & 15) | 112); -- version 7
    uuid_bytes := set_byte(uuid_bytes, 8, (get_byte(uuid_bytes, 8) & 63) | 128); -- variant 10xx
    RETURN encode(uuid_bytes, 'hex')::UUID;
END;
$$ LANGUAGE plpgsql VOLATILE;

-- 1. USERS (ADMIN operates the web app; USER represents transfer/payer role, extensible via future migrations)
CREATE TABLE users (
    id            UUID        PRIMARY KEY DEFAULT generate_uuidv7(),
    username      TEXT        NOT NULL CHECK (LENGTH(username) BETWEEN 3 AND 50),
    password_hash TEXT        NOT NULL CHECK (LENGTH(password_hash) <= 255),
    full_name     TEXT        NOT NULL CHECK (LENGTH(full_name) BETWEEN 1 AND 120),
    role          TEXT        NOT NULL CHECK (role IN ('ADMIN', 'USER')),
    is_active     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_users_username_lower ON users (LOWER(username));

-- 2. CATEGORIES
CREATE TABLE categories (
    id          UUID        PRIMARY KEY DEFAULT generate_uuidv7(),
    name        TEXT        NOT NULL CHECK (LENGTH(name) BETWEEN 1 AND 120),
    type        TEXT        NOT NULL CHECK (type IN ('MENU_ITEM', 'INGREDIENT', 'EXPENSE_CATEGORY', 'INCOME_CATEGORY')),
    description TEXT        CHECK (description IS NULL OR LENGTH(description) <= 500),
    is_active   BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_categories_name_type ON categories (LOWER(name), type);
CREATE INDEX idx_categories_type_active ON categories (type) WHERE is_active = TRUE;

-- 3. PRODUCTS (Menu Items & Ingredients with quantity tracking)
CREATE TABLE products (
    id                  UUID           PRIMARY KEY DEFAULT generate_uuidv7(),
    category_id         UUID           NOT NULL REFERENCES categories (id) ON DELETE RESTRICT,
    sku                 TEXT           NOT NULL CHECK (LENGTH(sku) BETWEEN 1 AND 50),
    name                TEXT           NOT NULL CHECK (LENGTH(name) BETWEEN 1 AND 150),
    product_kind        TEXT           NOT NULL CHECK (product_kind IN ('MENU_ITEM', 'INGREDIENT')),
    unit                TEXT           NOT NULL CHECK (LENGTH(unit) BETWEEN 1 AND 30),
    sell_price          NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (sell_price >= 0),
    cost_price          NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (cost_price >= 0),
    imported_qty        NUMERIC(12, 3) NOT NULL DEFAULT 0 CHECK (imported_qty >= 0),
    stock_qty           NUMERIC(12, 3) NOT NULL DEFAULT 0 CHECK (stock_qty >= 0),
    sold_qty            NUMERIC(12, 3) NOT NULL DEFAULT 0 CHECK (sold_qty >= 0),
    low_stock_threshold NUMERIC(12, 3) NOT NULL DEFAULT 0 CHECK (low_stock_threshold >= 0),
    track_inventory     BOOLEAN        NOT NULL DEFAULT TRUE,
    status              TEXT           NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'OUT_OF_STOCK', 'INACTIVE')),
    version             BIGINT         NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_products_sku_lower ON products (LOWER(sku));
CREATE INDEX idx_products_category_id ON products (category_id);
CREATE INDEX idx_products_kind_status ON products (product_kind, status);
CREATE INDEX idx_products_low_stock ON products (stock_qty)
    WHERE track_inventory = TRUE AND status = 'ACTIVE';

-- 4. SALES_CHANNELS (Direct, ShopeeFood, GrabFood, BeFood...)
CREATE TABLE sales_channels (
    id                          UUID          PRIMARY KEY DEFAULT generate_uuidv7(),
    code                        TEXT          NOT NULL CHECK (LENGTH(code) BETWEEN 2 AND 40),
    name                        TEXT          NOT NULL CHECK (LENGTH(name) BETWEEN 1 AND 100),
    default_commission_rate     NUMERIC(5, 2) NOT NULL DEFAULT 0 CHECK (default_commission_rate BETWEEN 0 AND 100),
    default_payment_type        TEXT          NOT NULL CHECK (default_payment_type IN ('CASH', 'BANK_QR', 'APP_PREPAID', 'APP_COD')),
    require_external_order_code BOOLEAN       NOT NULL DEFAULT FALSE,
    is_active                   BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at                  TIMESTAMPTZ   NOT NULL DEFAULT NOW(),
    updated_at                  TIMESTAMPTZ   NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_sales_channels_code_upper ON sales_channels (UPPER(code));

-- 5. FUNDS (3 Funds: CASH, BANK, APP_WALLET)
CREATE TABLE funds (
    id         UUID           PRIMARY KEY DEFAULT generate_uuidv7(),
    code       TEXT           NOT NULL CHECK (LENGTH(code) BETWEEN 2 AND 50),
    name       TEXT           NOT NULL CHECK (LENGTH(name) BETWEEN 1 AND 120),
    fund_type  TEXT           NOT NULL CHECK (fund_type IN ('CASH', 'BANK', 'APP_WALLET')),
    channel_id UUID           REFERENCES sales_channels (id) ON DELETE RESTRICT,
    balance    NUMERIC(14, 2) NOT NULL DEFAULT 0,
    version    BIGINT         NOT NULL DEFAULT 0,
    is_active  BOOLEAN        NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_funds_channel_for_app_wallet CHECK (
        (fund_type = 'APP_WALLET' AND channel_id IS NOT NULL)
        OR (fund_type IN ('CASH', 'BANK') AND channel_id IS NULL)
    )
);

CREATE UNIQUE INDEX uq_funds_code_upper ON funds (UPPER(code));
CREATE UNIQUE INDEX uq_funds_channel_id ON funds (channel_id) WHERE channel_id IS NOT NULL;

-- 6. ORDERS
CREATE TABLE orders (
    id                  UUID           PRIMARY KEY DEFAULT generate_uuidv7(),
    order_code          TEXT           NOT NULL CHECK (LENGTH(order_code) BETWEEN 8 AND 40),
    external_order_code TEXT           CHECK (external_order_code IS NULL OR LENGTH(external_order_code) <= 80),
    channel_id          UUID           NOT NULL REFERENCES sales_channels (id) ON DELETE RESTRICT,
    payment_type        TEXT           NOT NULL CHECK (payment_type IN ('CASH', 'BANK_QR', 'APP_PREPAID', 'APP_COD')),
    gross_amount        NUMERIC(14, 2) NOT NULL CHECK (gross_amount >= 0),
    commission_rate     NUMERIC(5, 2)  NOT NULL DEFAULT 0 CHECK (commission_rate BETWEEN 0 AND 100),
    commission_fee      NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (commission_fee >= 0),
    net_amount          NUMERIC(14, 2) NOT NULL CHECK (net_amount >= 0),
    payment_status      TEXT           NOT NULL DEFAULT 'PENDING'
                                       CHECK (payment_status IN ('PENDING', 'PAID', 'EXPIRED', 'OVERPAID', 'CANCELLED')),
    note                TEXT           CHECK (note IS NULL OR LENGTH(note) <= 500),
    cancel_reason       TEXT           CHECK (cancel_reason IS NULL OR LENGTH(cancel_reason) <= 300),
    created_by          UUID           NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    version             BIGINT         NOT NULL DEFAULT 0,
    paid_at             TIMESTAMPTZ,
    created_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_orders_net_amount_valid CHECK (net_amount = gross_amount - commission_fee)
);

CREATE UNIQUE INDEX uq_orders_order_code ON orders (order_code);
CREATE UNIQUE INDEX uq_orders_channel_external_active
    ON orders (channel_id, external_order_code)
    WHERE external_order_code IS NOT NULL AND payment_status <> 'CANCELLED';
CREATE INDEX idx_orders_channel_id ON orders (channel_id);
CREATE INDEX idx_orders_created_by ON orders (created_by);
CREATE INDEX idx_orders_created_at ON orders (created_at DESC);
CREATE INDEX idx_orders_status_created ON orders (payment_status, created_at DESC);

-- 7. ORDER_ITEMS
CREATE TABLE order_items (
    id                    UUID           PRIMARY KEY DEFAULT generate_uuidv7(),
    order_id              UUID           NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id            UUID           NOT NULL REFERENCES products (id) ON DELETE RESTRICT,
    product_name_snapshot TEXT           NOT NULL CHECK (LENGTH(product_name_snapshot) BETWEEN 1 AND 150),
    unit_snapshot         TEXT           NOT NULL CHECK (LENGTH(unit_snapshot) BETWEEN 1 AND 30),
    quantity              NUMERIC(12, 3) NOT NULL CHECK (quantity > 0),
    unit_price            NUMERIC(14, 2) NOT NULL CHECK (unit_price >= 0),
    subtotal              NUMERIC(14, 2) NOT NULL CHECK (subtotal >= 0)
);

CREATE INDEX idx_order_items_order_id ON order_items (order_id);
CREATE INDEX idx_order_items_product_id ON order_items (product_id);

-- 8. PAYMENT_ATTEMPTS (Idempotency Key + 5-min TTL + Payer Role + Race Protection)
CREATE TABLE payment_attempts (
    id                UUID           PRIMARY KEY DEFAULT generate_uuidv7(),
    order_id          UUID           NOT NULL REFERENCES orders (id) ON DELETE RESTRICT,
    idempotency_key   UUID           NOT NULL,
    payment_reference TEXT           NOT NULL CHECK (LENGTH(payment_reference) BETWEEN 8 AND 40),
    payment_type      TEXT           NOT NULL CHECK (payment_type IN ('CASH', 'BANK_QR', 'APP_PREPAID', 'APP_COD')),
    payer_role        TEXT           NOT NULL DEFAULT 'USER' CHECK (payer_role IN ('USER', 'ADMIN')),
    payer_name        TEXT           CHECK (payer_name IS NULL OR LENGTH(payer_name) <= 150),
    expected_amount   NUMERIC(14, 2) NOT NULL CHECK (expected_amount >= 0),
    received_amount   NUMERIC(14, 2) NOT NULL DEFAULT 0 CHECK (received_amount >= 0),
    status            TEXT           NOT NULL DEFAULT 'INITIATED'
                                     CHECK (status IN (
                                         'INITIATED', 'AWAITING_PAYMENT', 'PAID',
                                         'EXPIRED', 'FAILED', 'OVERPAID', 'UNDERPAID', 'CANCELLED'
                                     )),
    reconcile_status  TEXT           NOT NULL DEFAULT 'NONE'
                                     CHECK (reconcile_status IN (
                                         'NONE', 'LATE_PAYMENT_RECEIVED', 'DUPLICATE_PAYMENT',
                                         'MANUAL_REVIEW', 'RESOLVED'
                                     )),
    qr_payload        TEXT           CHECK (qr_payload IS NULL OR LENGTH(qr_payload) <= 1000),
    expires_at        TIMESTAMPTZ,
    last_checked_at   TIMESTAMPTZ,
    check_count       INTEGER        NOT NULL DEFAULT 0 CHECK (check_count >= 0),
    paid_at           TIMESTAMPTZ,
    created_by        UUID           NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    version           BIGINT         NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_payment_attempts_qr_expiry CHECK (
        payment_type <> 'BANK_QR' OR expires_at IS NOT NULL
    )
);

CREATE UNIQUE INDEX uq_payment_attempts_idempotency_key ON payment_attempts (idempotency_key);
CREATE UNIQUE INDEX uq_payment_attempts_reference ON payment_attempts (payment_reference);
CREATE UNIQUE INDEX uq_payment_attempts_one_active_per_order
    ON payment_attempts (order_id)
    WHERE status IN ('INITIATED', 'AWAITING_PAYMENT');
CREATE UNIQUE INDEX uq_payment_attempts_one_paid_per_order
    ON payment_attempts (order_id)
    WHERE status = 'PAID';
CREATE INDEX idx_payment_attempts_order_id ON payment_attempts (order_id);
CREATE INDEX idx_payment_attempts_created_by ON payment_attempts (created_by);
CREATE INDEX idx_payment_attempts_expiring
    ON payment_attempts (expires_at)
    WHERE status = 'AWAITING_PAYMENT';
CREATE INDEX idx_payment_attempts_reconcile
    ON payment_attempts (updated_at DESC)
    WHERE reconcile_status IN ('LATE_PAYMENT_RECEIVED', 'DUPLICATE_PAYMENT', 'MANUAL_REVIEW');

-- 9. LEDGER_TRANSACTIONS
CREATE TABLE ledger_transactions (
    id                 UUID           PRIMARY KEY DEFAULT generate_uuidv7(),
    tx_code            TEXT           NOT NULL CHECK (LENGTH(tx_code) BETWEEN 8 AND 40),
    tx_type            TEXT           NOT NULL CHECK (tx_type IN ('INCOME', 'EXPENSE', 'TRANSFER_SETTLEMENT', 'REFUND_REVERSAL')),
    fund_id            UUID           NOT NULL REFERENCES funds (id) ON DELETE RESTRICT,
    target_fund_id     UUID           REFERENCES funds (id) ON DELETE RESTRICT,
    order_id           UUID           REFERENCES orders (id) ON DELETE RESTRICT,
    payment_attempt_id UUID           REFERENCES payment_attempts (id) ON DELETE RESTRICT,
    category_id        UUID           REFERENCES categories (id) ON DELETE RESTRICT,
    amount             NUMERIC(14, 2) NOT NULL CHECK (amount > 0),
    balance_after      NUMERIC(14, 2) NOT NULL,
    external_ref_id    TEXT           CHECK (external_ref_id IS NULL OR LENGTH(external_ref_id) <= 120),
    description        TEXT           NOT NULL CHECK (LENGTH(description) BETWEEN 1 AND 500),
    occurred_at        TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    created_by         UUID           NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    is_deleted         BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_ledger_settlement_target CHECK (
        (tx_type = 'TRANSFER_SETTLEMENT' AND target_fund_id IS NOT NULL AND target_fund_id <> fund_id)
        OR (tx_type IN ('INCOME', 'EXPENSE', 'REFUND_REVERSAL') AND target_fund_id IS NULL)
    )
);

CREATE UNIQUE INDEX uq_ledger_tx_code ON ledger_transactions (tx_code);
CREATE UNIQUE INDEX uq_ledger_external_ref_id ON ledger_transactions (external_ref_id) WHERE external_ref_id IS NOT NULL;
CREATE UNIQUE INDEX uq_ledger_single_income_per_order
    ON ledger_transactions (order_id)
    WHERE order_id IS NOT NULL AND tx_type = 'INCOME' AND is_deleted = FALSE;
CREATE INDEX idx_ledger_fund_id ON ledger_transactions (fund_id);
CREATE INDEX idx_ledger_target_fund_id ON ledger_transactions (target_fund_id) WHERE target_fund_id IS NOT NULL;
CREATE INDEX idx_ledger_order_id ON ledger_transactions (order_id) WHERE order_id IS NOT NULL;
CREATE INDEX idx_ledger_payment_attempt_id ON ledger_transactions (payment_attempt_id) WHERE payment_attempt_id IS NOT NULL;
CREATE INDEX idx_ledger_category_id ON ledger_transactions (category_id) WHERE category_id IS NOT NULL;
CREATE INDEX idx_ledger_created_by ON ledger_transactions (created_by);
CREATE INDEX idx_ledger_active_occurred ON ledger_transactions (occurred_at DESC, tx_type) WHERE is_deleted = FALSE;

-- 10. INVENTORY_MOVEMENTS
CREATE TABLE inventory_movements (
    id             UUID           PRIMARY KEY DEFAULT generate_uuidv7(),
    product_id     UUID           NOT NULL REFERENCES products (id) ON DELETE RESTRICT,
    movement_type  TEXT           NOT NULL CHECK (movement_type IN ('IMPORT', 'SALE', 'CANCEL_RESTORE', 'ADJUSTMENT')),
    quantity_delta NUMERIC(12, 3) NOT NULL CHECK (quantity_delta <> 0),
    stock_after    NUMERIC(12, 3) NOT NULL CHECK (stock_after >= 0),
    unit_cost      NUMERIC(14, 2) CHECK (unit_cost IS NULL OR unit_cost >= 0),
    ref_order_id   UUID           REFERENCES orders (id) ON DELETE RESTRICT,
    ref_ledger_id  UUID           REFERENCES ledger_transactions (id) ON DELETE RESTRICT,
    note           TEXT           CHECK (note IS NULL OR LENGTH(note) <= 300),
    created_by     UUID           NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_inv_movements_product_created ON inventory_movements (product_id, created_at DESC);
CREATE INDEX idx_inv_movements_ref_order ON inventory_movements (ref_order_id) WHERE ref_order_id IS NOT NULL;
CREATE INDEX idx_inv_movements_ref_ledger ON inventory_movements (ref_ledger_id) WHERE ref_ledger_id IS NOT NULL;
CREATE INDEX idx_inv_movements_created_by ON inventory_movements (created_by);

-- 11. BANK_WEBHOOK_LOGS
CREATE TABLE bank_webhook_logs (
    id                         UUID           PRIMARY KEY DEFAULT generate_uuidv7(),
    provider                   TEXT           NOT NULL CHECK (provider IN ('SEPAY', 'CASSO')),
    provider_tx_id             TEXT           NOT NULL CHECK (LENGTH(provider_tx_id) BETWEEN 1 AND 120),
    transfer_amount            NUMERIC(14, 2) NOT NULL CHECK (transfer_amount >= 0),
    transfer_content           TEXT           NOT NULL,
    matched_payment_attempt_id UUID           REFERENCES payment_attempts (id) ON DELETE SET NULL,
    matched_order_id           UUID           REFERENCES orders (id) ON DELETE SET NULL,
    process_status             TEXT           NOT NULL CHECK (process_status IN (
                                                  'PROCESSED', 'LATE_PROCESSED', 'DUPLICATE_PAYMENT_FOR_ORDER',
                                                  'UNMATCHED', 'AMOUNT_MISMATCH', 'DUPLICATE_WEBHOOK', 'FAILED'
                                              )),
    raw_payload                JSONB          NOT NULL,
    received_at                TIMESTAMPTZ    NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX uq_bank_webhook_provider_tx ON bank_webhook_logs (provider, provider_tx_id);
CREATE INDEX idx_bank_webhook_payment_attempt ON bank_webhook_logs (matched_payment_attempt_id) WHERE matched_payment_attempt_id IS NOT NULL;
CREATE INDEX idx_bank_webhook_matched_order ON bank_webhook_logs (matched_order_id) WHERE matched_order_id IS NOT NULL;
CREATE INDEX idx_bank_webhook_attention ON bank_webhook_logs (received_at DESC)
    WHERE process_status IN ('DUPLICATE_PAYMENT_FOR_ORDER', 'UNMATCHED', 'AMOUNT_MISMATCH', 'FAILED');

-- =====================================================================
-- DEFAULT SEED DATA (Sales Channels & 3 Funds)
-- =====================================================================
INSERT INTO sales_channels (code, name, default_commission_rate, default_payment_type, require_external_order_code)
VALUES
    ('DIRECT',     'Bán tại quầy', 0.00,  'CASH',        FALSE),
    ('SHOPEEFOOD', 'ShopeeFood',   25.00, 'APP_PREPAID', TRUE),
    ('GRABFOOD',   'GrabFood',     25.00, 'APP_PREPAID', TRUE);

INSERT INTO funds (code, name, fund_type, channel_id, balance)
VALUES
    ('CASH', 'Tiền mặt tại két', 'CASH', NULL, 0.00),
    ('BANK', 'Tài khoản ngân hàng', 'BANK', NULL, 0.00);

INSERT INTO funds (code, name, fund_type, channel_id, balance)
SELECT
    code || '_WALLET',
    'Ví chờ đối soát ' || name,
    'APP_WALLET',
    id,
    0.00
FROM sales_channels
WHERE code IN ('SHOPEEFOOD', 'GRABFOOD');
