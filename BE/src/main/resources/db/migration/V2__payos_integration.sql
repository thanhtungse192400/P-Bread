-- =====================================================================
-- Flyway V2: PayOS PaymentLink fields, atomic orderCode sequence & provider check
-- =====================================================================

-- Sequence ensuring unique positive 53-bit integer orderCode for PayOS API
CREATE SEQUENCE IF NOT EXISTS payos_order_code_seq
    START WITH 100001
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 20;

ALTER TABLE payment_attempts
    ADD COLUMN payos_order_code BIGINT,
    ADD COLUMN payos_payment_link_id TEXT CHECK (payos_payment_link_id IS NULL OR LENGTH(payos_payment_link_id) <= 120),
    ADD COLUMN checkout_url TEXT CHECK (checkout_url IS NULL OR LENGTH(checkout_url) <= 1000);

CREATE UNIQUE INDEX uq_payment_attempts_payos_order_code
    ON payment_attempts (payos_order_code)
    WHERE payos_order_code IS NOT NULL;

CREATE UNIQUE INDEX uq_payment_attempts_payos_link_id
    ON payment_attempts (payos_payment_link_id)
    WHERE payos_payment_link_id IS NOT NULL;

-- Expand bank_webhook_logs.provider to include PAYOS
ALTER TABLE bank_webhook_logs
    DROP CONSTRAINT IF EXISTS bank_webhook_logs_provider_check;

ALTER TABLE bank_webhook_logs
    ADD CONSTRAINT bank_webhook_logs_provider_check
    CHECK (provider IN ('PAYOS', 'SEPAY', 'CASSO'));
