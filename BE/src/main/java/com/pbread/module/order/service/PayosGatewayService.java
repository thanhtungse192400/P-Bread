package com.pbread.module.order.service;

import vn.payos.model.v2.paymentRequests.PaymentLinkStatus;
import vn.payos.model.webhooks.Webhook;

import java.math.BigDecimal;
import java.time.Instant;

public interface PayosGatewayService {

    record CreatedPayosLink(
            long payosOrderCode,
            String paymentLinkId,
            String checkoutUrl,
            String qrCode,
            Instant expiresAt
    ) {
    }

    record RemotePaymentStatus(
            PaymentLinkStatus status,
            BigDecimal amountPaid,
            String latestTxReference,
            String payerName
    ) {
    }

    record VerifiedWebhookPayload(
            long payosOrderCode,
            BigDecimal amount,
            String description,
            String reference,
            String paymentLinkId,
            String payerName
    ) {
    }

    CreatedPayosLink createPaymentLink(long payosOrderCode, BigDecimal amountVnd, String description, Instant expiresAt);

    RemotePaymentStatus queryPaymentStatus(long payosOrderCode);

    void cancelPaymentLinkQuietly(long payosOrderCode, String reason);

    VerifiedWebhookPayload verifyWebhook(Webhook webhookBody);
}
