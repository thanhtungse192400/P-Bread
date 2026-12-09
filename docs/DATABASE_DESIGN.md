# Thiết kế Cơ sở Dữ liệu — P-Bread (PostgreSQL 16 + UUIDv7 + Docker/Flyway)

Tài liệu thiết kế CSDL cho **P-Bread** theo đúng 3 cấp độ:
1. **Sơ đồ DB Logic (Logical Data Model — Chuẩn hóa 3NF, 100% UUIDv7)**
2. **Sơ đồ Conceptual (Conceptual Data Model — 5 Miền nghiệp vụ)**
3. **Thiết kế DB Vật lý (Physical PostgreSQL 16 + DDL chuẩn Flyway `V1__init_schema.sql` + Chiến lược Locking, Timeout 5 phút, Rớt mạng & Docker Migration)**

---

## Phần 1: Sơ đồ DB Logic (Logical Data Model — 3NF)

### Các nâng cấp trọng yếu ở bản v2
- **100% Primary Key dùng `UUID` (UUIDv7 — chuẩn RFC 9562):** Sắp xếp theo thời gian (time-ordered) giúp B-tree index không bị phân mảnh như UUIDv4, đồng thời triệt tiêu hoàn toàn nguy cơ trùng ID và không lộ số lượng đơn hàng.
- **Tách riêng bảng `PaymentAttempt`:** Quản lý vòng đời từng phiên thanh toán, gắn **`idempotency_key`** (chống bấm thanh toán 2 lần), **`expires_at` (TTL 5 phút)** cho bộ đếm ngược, **`payment_reference`** (nhúng vào VietQR) và trạng thái đối soát khi rớt mạng / Webhook về muộn.
- **Sổ cái bất biến (`LedgerTransaction`) + `balance_after`:** Hỗ trợ bút toán hoàn/đảo (`REFUND_REVERSAL`) thay vì sửa đè số tiền, đảm bảo `Fund.balance` luôn khớp 100% sao kê.
- **Nhật ký Webhook thô (`BankWebhookLog`):** Bắt trọn mọi biến động số dư kể cả chuyển sai nội dung, chuyển thiếu, chuyển 2 lần (`DUPLICATE_PAYMENT_FOR_ORDER`) hoặc rớt mạng rồi Webhook đến sau khi đã quá 5 phút.

```mermaid
erDiagram
    User ||--o{ Order : "creates"
    User ||--o{ PaymentAttempt : "initiates"
    User ||--o{ LedgerTransaction : "records"
    User ||--o{ InventoryMovement : "performs"

    Category ||--o{ Product : "classifies"
    Category ||--o{ LedgerTransaction : "categorizes"

    SalesChannel ||--o{ Order : "originates"
    SalesChannel ||--o| Fund : "has_settlement_wallet"

    Order ||--|{ OrderItem : "contains"
    Product ||--o{ OrderItem : "ordered_as"

    Order ||--o{ PaymentAttempt : "paid_via"
    PaymentAttempt ||--o{ BankWebhookLog : "matched_by"
    PaymentAttempt ||--o{ LedgerTransaction : "settles_into"

    Order ||--o{ LedgerTransaction : "generates_cashflow"
    Order ||--o{ InventoryMovement : "deducts_or_restores"

    Fund ||--o{ LedgerTransaction : "source_fund"
    Fund ||--o{ LedgerTransaction : "target_fund_for_settlement"

    LedgerTransaction ||--o{ InventoryMovement : "links_purchase_import"
    Product ||--o{ InventoryMovement : "tracks_quantity"

    User {
        UUID id PK "UUIDv7"
        String username UK
        String password_hash
        String full_name
        Enum role "ADMIN | USER"
        Boolean is_active
        DateTime created_at
        DateTime updated_at
    }

    Category {
        UUID id PK "UUIDv7"
        String name
        Enum type "MENU_ITEM | INGREDIENT | EXPENSE_CATEGORY | INCOME_CATEGORY"
        String description
        Boolean is_active
        DateTime created_at
        DateTime updated_at
    }

    Product {
        UUID id PK "UUIDv7"
        UUID category_id FK
        String sku UK
        String name
        Enum product_kind "MENU_ITEM | INGREDIENT"
        String unit "o | kg | qua | chai | ly"
        Decimal sell_price
        Decimal cost_price
        Decimal imported_qty
        Decimal stock_qty
        Decimal sold_qty
        Decimal low_stock_threshold
        Boolean track_inventory
        Enum status "ACTIVE | OUT_OF_STOCK | INACTIVE"
        Long version "Optimistic Lock"
        DateTime created_at
        DateTime updated_at
    }

    SalesChannel {
        UUID id PK "UUIDv7"
        String code UK "DIRECT | SHOPEEFOOD | GRABFOOD"
        String name
        Decimal default_commission_rate "0.00 - 100.00"
        Enum default_payment_type "CASH | BANK_QR | APP_PREPAID | APP_COD"
        Boolean require_external_order_code
        Boolean is_active
        DateTime created_at
        DateTime updated_at
    }

    Fund {
        UUID id PK "UUIDv7"
        String code UK "CASH | BANK | SHOPEEFOOD_WALLET | GRABFOOD_WALLET"
        String name
        Enum fund_type "CASH | BANK | APP_WALLET"
        UUID channel_id FK "Nullable, Unique cho APP_WALLET"
        Decimal balance
        Long version "Optimistic Lock"
        Boolean is_active
        DateTime created_at
        DateTime updated_at
    }

    Order {
        UUID id PK "UUIDv7"
        String order_code UK "Sinh tu UUIDv7 (vd PB019B02A4F8K9)"
        String external_order_code "Ma don Shopee/Grab"
        UUID channel_id FK
        Enum payment_type "CASH | BANK_QR | APP_PREPAID | APP_COD"
        Decimal gross_amount
        Decimal commission_rate
        Decimal commission_fee
        Decimal net_amount
        Enum payment_status "PENDING | PAID | EXPIRED | OVERPAID | CANCELLED"
        String note
        String cancel_reason
        UUID created_by FK
        Long version "Optimistic Lock"
        DateTime paid_at
        DateTime created_at
        DateTime updated_at
    }

    OrderItem {
        UUID id PK "UUIDv7"
        UUID order_id FK
        UUID product_id FK
        String product_name_snapshot
        String unit_snapshot
        Decimal quantity
        Decimal unit_price
        Decimal subtotal
    }

    PaymentAttempt {
        UUID id PK "UUIDv7"
        UUID order_id FK
        UUID idempotency_key UK "Chong bam chuyen khoan 2 lan"
        String payment_reference UK "Ma nhung noi dung VietQR"
        Enum payment_type "CASH | BANK_QR | APP_PREPAID | APP_COD"
        Decimal expected_amount
        Decimal received_amount
        Enum status "INITIATED | AWAITING_PAYMENT | PAID | EXPIRED | FAILED | OVERPAID | UNDERPAID | CANCELLED"
        Enum reconcile_status "NONE | LATE_PAYMENT_RECEIVED | DUPLICATE_PAYMENT | MANUAL_REVIEW | RESOLVED"
        String qr_payload "Nullable"
        DateTime expires_at "created_at + 5 phut cho BANK_QR"
        DateTime last_checked_at "Lan cuoi check trang thai voi kenh thanh toan"
        Integer check_count
        DateTime paid_at
        UUID created_by FK
        Long version "Optimistic Lock"
        DateTime created_at
        DateTime updated_at
    }

    LedgerTransaction {
        UUID id PK "UUIDv7"
        String tx_code UK "Sinh tu UUIDv7"
        Enum tx_type "INCOME | EXPENSE | TRANSFER_SETTLEMENT | REFUND_REVERSAL"
        UUID fund_id FK
        UUID target_fund_id FK "Nullable, dung cho Settlement"
        UUID order_id FK "Nullable"
        UUID payment_attempt_id FK "Nullable"
        UUID category_id FK "Nullable"
        Decimal amount
        Decimal balance_after "So du quy ngay sau but toan"
        String external_ref_id UK "Ma GD ngan hang chong trung"
        String description
        DateTime occurred_at
        UUID created_by FK
        Boolean is_deleted
        DateTime created_at
        DateTime updated_at
    }

    InventoryMovement {
        UUID id PK "UUIDv7"
        UUID product_id FK
        Enum movement_type "IMPORT | SALE | CANCEL_RESTORE | ADJUSTMENT"
        Decimal quantity_delta
        Decimal stock_after
        Decimal unit_cost "Nullable"
        UUID ref_order_id FK "Nullable"
        UUID ref_ledger_id FK "Nullable"
        String note
        UUID created_by FK
        DateTime created_at
    }

    BankWebhookLog {
        UUID id PK "UUIDv7"
        Enum provider "SEPAY | CASSO"
        String provider_tx_id UK
        Decimal transfer_amount
        String transfer_content
        UUID matched_payment_attempt_id FK "Nullable"
        UUID matched_order_id FK "Nullable"
        Enum process_status "PROCESSED | LATE_PROCESSED | DUPLICATE_PAYMENT_FOR_ORDER | UNMATCHED | AMOUNT_MISMATCH | DUPLICATE_WEBHOOK | FAILED"
        JSON raw_payload
        DateTime received_at
    }
```

---

## Phần 2: Sơ đồ Conceptual (Conceptual Data Model)

```mermaid
flowchart TB
    subgraph IAM["1. Quản trị & Phân quyền"]
        U["Người dùng (Chủ quán / Nhân viên)"]
    end

    subgraph Catalog["2. Danh mục, Món bán & Nguyên liệu"]
        CAT["Danh mục (Món bán / Nguyên liệu / Thu-Chi)"]
        PROD["Sản phẩm & Nguyên liệu (Số lượng nhập / tồn / bán)"]
        INV["Nhật ký biến động số lượng"]
        CAT --- PROD
        PROD --- INV
    end

    subgraph Sales["3. Đơn hàng & Kênh bán"]
        CH["Kênh bán (Tại quầy / ShopeeFood / GrabFood)"]
        ORD["Đơn hàng & Biên lai (UUIDv7)"]
        ITEM["Chi tiết món trong đơn"]
        CH -->|"Phát sinh đơn & % chiết khấu"| ORD
        ORD --- ITEM
    end

    subgraph Payment["4. Thanh toán, Idempotency & Timeout 5 phút"]
        PAY["Phiên thanh toán (Idempotency Key + QR + TTL 5p)"]
        HOOK["Webhook Ngân hàng (SePay / Casso)"]
        HOOK -->|"Khớp mã QR / Xử lý trễ mạng / Chống chuyển 2 lần"| PAY
    end

    subgraph Finance["5. Sổ Thu-Chi bất biến & 3 Quỹ"]
        FUND["3 Quỹ (Tiền mặt / Ngân hàng / Ví App chờ đối soát)"]
        LED["Sổ cái Thu / Chi / Tất toán / Hoàn tiền"]
        FUND --- LED
    end

    U -->|"Tạo đơn & Khởi tạo thanh toán"| ORD
    ORD -->|"Tối đa 1 phiên QR đang chờ (Pessimistic Lock)"| PAY
    ITEM -->|"Trừ / Hoàn số lượng"| PROD
    PAY -->|"Chốt PAID -> Ghi dòng tiền duy nhất 1 lần"| LED
    LED -->|"Phiếu chi nhập hàng cập nhật tồn"| INV
    CH -->|"Mỗi app có 1 ví chờ đối soát"| FUND
```

---

## Phần 3: Cơ chế Chống Race Condition, Timeout 5 phút & Rớt mạng

```mermaid
sequenceDiagram
    participant FE as FE (Nhân viên + Countdown 5p)
    participant BE as Spring Boot (Pessimistic Lock)
    participant DB as PostgreSQL 16
    participant GW as SePay / Casso

    FE->>BE: POST /orders/{id}/payments (Header: Idempotency-Key = UUID)
    BE->>DB: BEGIN TX + SELECT * FROM orders WHERE id = ? FOR UPDATE
    BE->>DB: Kiểm tra idempotency_key & phiên AWAITING_PAYMENT đang mở
    alt Đã tồn tại idempotency_key (user bấm đúp / retry rớt mạng)
        BE-->>FE: Trả lại đúng PaymentAttempt cũ + remaining_seconds
    else Tạo phiên mới
        BE->>DB: INSERT payment_attempts (status=AWAITING_PAYMENT, expires_at=NOW()+5m)
        BE-->>FE: 201 Created (qr_payload, expires_at, server_now, remaining_seconds=300)
    end

    loop Trong 5 phút (Countdown & Re-check khi rớt mạng)
        FE->>BE: GET /payments/{attemptId}/status (hoặc SSE)
        Note over BE,GW: Nếu quá hạn hoặc chưa nhận Webhook -> BE chủ động query API đối soát cổng TT
    end

    alt Webhook về đúng hạn hoặc về muộn do rớt mạng
        GW->>BE: POST /webhooks/bank (provider_tx_id, content=payment_reference, amount)
        BE->>DB: BEGIN TX (Lock ordering: orders -> payment_attempts -> products -> funds)
        BE->>DB: INSERT bank_webhook_logs (UNIQUE provider+provider_tx_id chống lặp)
        BE->>DB: SELECT orders FOR UPDATE -> SELECT payment_attempts FOR UPDATE
        alt Order đang PENDING hoặc EXPIRED (rớt mạng xong tiền mới về)
            BE->>DB: Cập nhật PaymentAttempt -> PAID, Order -> PAID, trừ kho, +Quỹ BANK, ghi Ledger
        else Order đã PAID trước đó (khách chuyển 2 lần cùng 1 đơn)
            BE->>DB: KHÔNG cộng doanh thu lần 2! Đánh dấu OVERPAID / DUPLICATE_PAYMENT để hoàn tiền
        end
        BE-->>GW: 200 OK
    else Hết 5 phút & đối soát cuối vẫn chưa có tiền
        BE->>DB: SELECT orders FOR UPDATE -> PaymentAttempt -> EXPIRED, Order -> EXPIRED
    end
```

### Quy tắc Khóa Chống Deadlock (Bắt buộc trong `BE/`)
1. **Lock Ordering cố định duy nhất:** Khi nhiều bảng cần `SELECT ... FOR UPDATE`, **luôn khóa theo đúng thứ tự**:
   `orders` -> `payment_attempts` -> `products` (theo `id ASC`) -> `funds` (theo `id ASC`).
2. **Lock Timeout:** Thiết lập `SET LOCAL lock_timeout = '5s'` trong transaction thanh toán để fail-fast thay vì treo connection pool.
3. **2 lớp phòng thủ đồng thời:**
   - Tầng Application: `@Lock(LockModeType.PESSIMISTIC_WRITE)` trên `orders` và `funds`.
   - Tầng Database: Partial Unique Index `uq_payment_attempts_one_active_per_order` + `uq_payment_attempts_idempotency_key` + `uq_ledger_single_income_per_order` (chống tuyệt đối ghi doanh thu 2 lần ngay cả khi có lỗi code!).

---

## Phần 4: Thiết kế DB Vật lý (Physical PostgreSQL 16 + Docker/Flyway)

### 4.1. Chiến lược Docker & Flyway (Không sửa tay DB)
- Toàn bộ môi trường PostgreSQL chạy qua **Docker Compose** (`postgres:16-alpine` + named volume + healthcheck).
- `BE/` sử dụng **Flyway** (`spring.flyway.enabled=true`, `spring.flyway.clean-disabled=true`) và `spring.jpa.hibernate.ddl-auto=validate`.
- Mọi thay đổi bảng/cột/index chỉ được thực hiện bằng file migration mới tăng dần (`V1__...`, `V2__...`, `V3__...`); tuyệt đối không `ALTER TABLE` trực tiếp trong DB.
- **UUIDv7 trên PostgreSQL 16:** Vì PG16 chưa có `uuidv7()` built-in (PG18 mới có), `V1` tạo sẵn hàm SQL `generate_uuidv7()` chuẩn **RFC 9562** làm `DEFAULT` cho seed/SQL, đồng thời tầng Java `BE/` dùng `UuidCreator.getTimeOrderedEpoch()` sinh UUIDv7 ngay khi khởi tạo Entity.

### 4.2. Script DDL chuẩn Flyway (`BE/src/main/resources/db/migration/V1__init_schema.sql`)

```sql
-- =====================================================================
-- P-Bread Physical Schema (PostgreSQL 16) — Flyway V1__init_schema.sql
-- 100% UUIDv7 Primary Keys | Pessimistic + DB-level Race Protection
-- =====================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- Hàm sinh UUIDv7 chuẩn RFC 9562 cho PostgreSQL 16 (48-bit unix_ts_ms + ver 7 + rand + var 10 + rand)
CREATE OR REPLACE FUNCTION generate_uuidv7() RETURNS UUID
AS $$
DECLARE
    unix_ts_ms BYTEA;
    uuid_bytes BYTEA;
BEGIN
    unix_ts_ms := SUBSTRING(int8send(FLOOR(EXTRACT(EPOCH FROM clock_timestamp()) * 1000)::BIGINT) FROM 3);
    uuid_bytes := unix_ts_ms || gen_random_bytes(10);
    uuid_bytes := set_byte(uuid_bytes, 6, (get_byte(uuid_bytes, 6) & 15) | 112); -- version 7 (0111)
    uuid_bytes := set_byte(uuid_bytes, 8, (get_byte(uuid_bytes, 8) & 63) | 128); -- variant 10xx
    RETURN encode(uuid_bytes, 'hex')::UUID;
END;
$$ LANGUAGE plpgsql VOLATILE;

-- 1. USERS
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

-- 5. FUNDS (3 Quỹ: CASH, BANK, APP_WALLET)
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

-- 6. ORDERS (Đơn hàng & Biên lai)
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

-- 7. ORDER_ITEMS (Chi tiết món trong biên lai)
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

-- 8. PAYMENT_ATTEMPTS (Idempotency Key + TTL 5 phút + Chống Race Condition & Rớt mạng)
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

-- Chống bấm thanh toán 2 lần bằng Idempotency Key
CREATE UNIQUE INDEX uq_payment_attempts_idempotency_key ON payment_attempts (idempotency_key);
-- Mã đối chiếu gắn vào nội dung VietQR duy nhất tuyệt đối
CREATE UNIQUE INDEX uq_payment_attempts_reference ON payment_attempts (payment_reference);
-- Chống Race Condition: 1 đơn hàng chỉ được phép có TỐI ĐA 1 phiên thanh toán đang chờ cùng lúc
CREATE UNIQUE INDEX uq_payment_attempts_one_active_per_order
    ON payment_attempts (order_id)
    WHERE status IN ('INITIATED', 'AWAITING_PAYMENT');
-- Chống Race Condition: 1 đơn hàng chỉ được phép có TỐI ĐA 1 phiên thanh toán chốt PAID
CREATE UNIQUE INDEX uq_payment_attempts_one_paid_per_order
    ON payment_attempts (order_id)
    WHERE status = 'PAID';

CREATE INDEX idx_payment_attempts_order_id ON payment_attempts (order_id);
CREATE INDEX idx_payment_attempts_created_by ON payment_attempts (created_by);
-- Index tối ưu cho job quét hết hạn 5 phút (timeout) & re-check trạng thái
CREATE INDEX idx_payment_attempts_expiring
    ON payment_attempts (expires_at)
    WHERE status = 'AWAITING_PAYMENT';
CREATE INDEX idx_payment_attempts_reconcile
    ON payment_attempts (updated_at DESC)
    WHERE reconcile_status IN ('LATE_PAYMENT_RECEIVED', 'DUPLICATE_PAYMENT', 'MANUAL_REVIEW');

-- 9. LEDGER_TRANSACTIONS (Sổ Thu / Chi bất biến + Tất toán Ví App + Hoàn tiền)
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
-- Idempotency tầng DB cho mã giao dịch ngân hàng (chống cộng tiền 2 lần)
CREATE UNIQUE INDEX uq_ledger_external_ref_id
    ON ledger_transactions (external_ref_id)
    WHERE external_ref_id IS NOT NULL;
-- Chống ghi doanh thu INCOME 2 lần cho cùng 1 đơn hàng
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

-- 10. INVENTORY_MOVEMENTS (Nhật ký nhập hàng / bán hàng / hoàn kho / kiểm kê)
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

-- 11. BANK_WEBHOOK_LOGS (Audit Webhook SePay / Casso + Xử lý chuyển 2 lần / rớt mạng / lệch tiền)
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
-- SEED DATA MẶC ĐỊNH (Kênh bán & 3 Quỹ khởi tạo)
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
```

### 4.3. Kiến trúc Docker cho PostgreSQL & Flyway Migration
```yaml
# docker-compose.yml (đặt tại root P-Bread/)
services:
  postgres:
    image: postgres:16-alpine
    container_name: pbread-postgres
    restart: unless-stopped
    environment:
      POSTGRES_DB: ${POSTGRES_DB:-pbread}
      POSTGRES_USER: ${POSTGRES_USER:-pbread_user}
      POSTGRES_PASSWORD: ${POSTGRES_PASSWORD:-pbread_dev_pass}
      TZ: Asia/Ho_Chi_Minh
    ports:
      - "${POSTGRES_PORT:-5432}:5432"
    volumes:
      - pbread_pgdata:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${POSTGRES_USER:-pbread_user} -d ${POSTGRES_DB:-pbread}"]
      interval: 5s
      timeout: 5s
      retries: 10

volumes:
  pbread_pgdata:
```
- **Nguyên tắc vận hành:** `BE/` chạy Flyway tự động khi khởi động (`ddl-auto=validate`, `flyway.clean-disabled=true`), kiểm thử migration trên container PostgreSQL sạch trước khi merge PR — tuyệt đối không can thiệp thủ công vào schema DB.
