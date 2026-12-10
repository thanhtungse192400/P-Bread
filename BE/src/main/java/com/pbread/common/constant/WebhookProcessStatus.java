package com.pbread.common.constant;

public enum WebhookProcessStatus {
    PROCESSED,
    LATE_PROCESSED,
    DUPLICATE_PAYMENT_FOR_ORDER,
    UNMATCHED,
    AMOUNT_MISMATCH,
    DUPLICATE_WEBHOOK,
    FAILED
}
