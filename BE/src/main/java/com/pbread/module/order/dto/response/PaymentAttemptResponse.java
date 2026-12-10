package com.pbread.module.order.dto.response;

import com.pbread.common.constant.PaymentAttemptStatus;
import com.pbread.common.constant.PaymentType;
import com.pbread.common.constant.ReconcileStatus;
import com.pbread.common.constant.UserRole;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class PaymentAttemptResponse {

    private final UUID id;
    private final UUID orderId;
    private final String orderCode;
    private final UUID idempotencyKey;
    private final String paymentReference;
    private final Long payosOrderCode;
    private final String payosPaymentLinkId;
    private final String checkoutUrl;
    private final String qrPayload;
    private final PaymentType paymentType;
    private final UserRole payerRole;
    private final String payerName;
    private final BigDecimal expectedAmount;
    private final BigDecimal receivedAmount;
    private final PaymentAttemptStatus status;
    private final ReconcileStatus reconcileStatus;
    private final Instant expiresAt;
    private final Instant serverNow;
    private final long remainingSeconds;
    private final Instant lastCheckedAt;
    private final int checkCount;
    private final Instant paidAt;
    private final Instant createdAt;
}
