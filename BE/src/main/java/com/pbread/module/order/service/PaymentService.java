package com.pbread.module.order.service;

import com.pbread.common.constant.PaymentType;
import com.pbread.common.constant.WebhookProcessStatus;
import com.pbread.module.order.dto.response.PaymentAttemptResponse;

import java.math.BigDecimal;
import java.util.UUID;

public interface PaymentService {

    record WebhookSettlementOutcome(
            WebhookProcessStatus processStatus,
            UUID matchedOrderId,
            UUID matchedAttemptId
    ) {
    }

    PaymentAttemptResponse initiatePayment(UUID orderId, UUID idempotencyKey, PaymentType requestedPaymentType);

    PaymentAttemptResponse checkPaymentStatus(UUID attemptId, boolean forceGatewayRefresh);

    PaymentAttemptResponse getActiveQrForDisplay();

    WebhookSettlementOutcome processVerifiedGatewayPayment(
            Long payosOrderCode,
            String paymentReferenceHint,
            BigDecimal transferAmount,
            String bankTxReference,
            String payerName
    );

    int sweepExpiredAttempts();
}
