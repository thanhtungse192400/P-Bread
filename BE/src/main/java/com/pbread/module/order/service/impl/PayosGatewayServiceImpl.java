package com.pbread.module.order.service.impl;

import com.pbread.common.constant.ErrorCode;
import com.pbread.config.PayosProperties;
import com.pbread.exception.AppException;
import com.pbread.exception.UnauthorizedException;
import com.pbread.module.order.service.PayosGatewayService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import vn.payos.PayOS;
import vn.payos.exception.PayOSException;
import vn.payos.exception.WebhookException;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkRequest;
import vn.payos.model.v2.paymentRequests.CreatePaymentLinkResponse;
import vn.payos.model.v2.paymentRequests.PaymentLink;
import vn.payos.model.v2.paymentRequests.Transaction;
import vn.payos.model.webhooks.Webhook;
import vn.payos.model.webhooks.WebhookData;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class PayosGatewayServiceImpl implements PayosGatewayService {

    private final PayosProperties payosProperties;

    @Override
    public CreatedPayosLink createPaymentLink(
            long payosOrderCode,
            BigDecimal amountVnd,
            String description,
            Instant expiresAt
    ) {
        PayOS client = requireConfiguredClient();
        long exactVnd = amountVnd.setScale(0, RoundingMode.HALF_UP).longValueExact();
        // Keep description <= 25 chars for Vietnamese bank VietQR transfer memo limits.
        String safeDesc = description.length() > 25 ? description.substring(0, 25) : description;

        try {
            CreatePaymentLinkRequest req = CreatePaymentLinkRequest.builder()
                    .orderCode(payosOrderCode)
                    .amount(exactVnd)
                    .description(safeDesc)
                    .returnUrl(payosProperties.getReturnUrl())
                    .cancelUrl(payosProperties.getCancelUrl())
                    .expiredAt(expiresAt.getEpochSecond())
                    .build();

            CreatePaymentLinkResponse res = client.paymentRequests().create(req);
            return new CreatedPayosLink(
                    payosOrderCode,
                    res.getPaymentLinkId(),
                    res.getCheckoutUrl(),
                    res.getQrCode(),
                    expiresAt
            );
        } catch (PayOSException ex) {
            log.error("PayOS createPaymentLink failed for orderCode={}: {}", payosOrderCode, ex.getMessage());
            throw new AppException(
                    ErrorCode.PAYMENT_GATEWAY_ERROR,
                    "PayOS rejected payment link creation: " + ex.getMessage()
            );
        }
    }

    @Override
    public RemotePaymentStatus queryPaymentStatus(long payosOrderCode) {
        PayOS client = requireConfiguredClient();
        try {
            PaymentLink paymentLink = client.paymentRequests().get(payosOrderCode);
            BigDecimal paid = paymentLink.getAmountPaid() != null
                    ? BigDecimal.valueOf(paymentLink.getAmountPaid()).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            String txRef = null;
            String payer = null;
            List<Transaction> txs = paymentLink.getTransactions();
            if (txs != null && !txs.isEmpty()) {
                Transaction last = txs.get(txs.size() - 1);
                txRef = last.getReference();
                payer = last.getCounterAccountName();
            }
            return new RemotePaymentStatus(paymentLink.getStatus(), paid, txRef, payer);
        } catch (PayOSException ex) {
            log.warn("PayOS status query failed for orderCode={} (likely temporary network drop): {}",
                    payosOrderCode, ex.getMessage());
            return null;
        }
    }

    @Override
    public void cancelPaymentLinkQuietly(long payosOrderCode, String reason) {
        if (!isConfigured()) {
            return;
        }
        try {
            requireConfiguredClient().paymentRequests().cancel(payosOrderCode, reason);
        } catch (Exception ex) {
            log.debug("Best-effort PayOS link cancel skipped for orderCode={}: {}", payosOrderCode, ex.getMessage());
        }
    }

    @Override
    public VerifiedWebhookPayload verifyWebhook(Webhook webhookBody) {
        PayOS client = requireConfiguredClient();
        try {
            WebhookData verified = client.webhooks().verify(webhookBody);
            return new VerifiedWebhookPayload(
                    verified.getOrderCode(),
                    BigDecimal.valueOf(verified.getAmount()).setScale(2, RoundingMode.HALF_UP),
                    verified.getDescription(),
                    verified.getReference(),
                    verified.getPaymentLinkId(),
                    verified.getCounterAccountName()
            );
        } catch (WebhookException ex) {
            log.warn("PayOS webhook signature verification failed: {}", ex.getMessage());
            throw new UnauthorizedException(ErrorCode.INVALID_TOKEN, "Invalid PayOS webhook signature");
        } catch (PayOSException ex) {
            throw new AppException(ErrorCode.PAYMENT_GATEWAY_ERROR, "PayOS webhook verification error: " + ex.getMessage());
        }
    }

    private boolean isConfigured() {
        return StringUtils.hasText(payosProperties.getClientId())
                && StringUtils.hasText(payosProperties.getApiKey())
                && StringUtils.hasText(payosProperties.getChecksumKey());
    }

    private PayOS requireConfiguredClient() {
        if (!isConfigured()) {
            throw new AppException(
                    ErrorCode.PAYMENT_GATEWAY_ERROR,
                    "PayOS credentials (PAYOS_CLIENT_ID, PAYOS_API_KEY, PAYOS_CHECKSUM_KEY) are not configured in .env"
            );
        }
        return new PayOS(
                payosProperties.getClientId().trim(),
                payosProperties.getApiKey().trim(),
                payosProperties.getChecksumKey().trim()
        );
    }
}
