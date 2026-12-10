package com.pbread.module.webhook.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pbread.common.constant.WebhookProcessStatus;
import com.pbread.common.response.PageResponse;
import com.pbread.common.util.PageableUtils;
import com.pbread.module.order.service.PaymentService;
import com.pbread.module.order.service.PayosGatewayService;
import com.pbread.module.webhook.dto.response.WebhookLogResponse;
import com.pbread.module.webhook.entity.BankWebhookLog;
import com.pbread.module.webhook.repository.BankWebhookLogRepository;
import com.pbread.module.webhook.service.WebhookService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import vn.payos.model.webhooks.Webhook;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookServiceImpl implements WebhookService {

    private static final String PROVIDER_PAYOS = "PAYOS";
    private static final long PAYOS_DASHBOARD_TEST_ORDER_CODE = 123L;
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "receivedAt");

    private final PayosGatewayService payosGatewayService;
    private final PaymentService paymentService;
    private final BankWebhookLogRepository webhookLogRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WebhookLogResponse handlePayosWebhook(Webhook webhookPayload) {
        PayosGatewayService.VerifiedWebhookPayload verified = payosGatewayService.verifyWebhook(webhookPayload);

        // PayOS dashboard sends a verification ping with orderCode=123 when saving the Webhook URL
        if (verified.payosOrderCode() == PAYOS_DASHBOARD_TEST_ORDER_CODE) {
            log.info("Accepted PayOS webhook confirmation ping (orderCode=123)");
            return WebhookLogResponse.builder()
                    .provider(PROVIDER_PAYOS)
                    .providerTxId("PAYOS_PING_123")
                    .transferAmount(BigDecimal.ZERO)
                    .transferContent("PayOS Webhook Verification Ping")
                    .processStatus(WebhookProcessStatus.PROCESSED)
                    .receivedAt(Instant.now())
                    .build();
        }

        String providerTxId = StringUtils.hasText(verified.reference())
                ? verified.reference().trim()
                : "PAYOS_" + verified.payosOrderCode();

        Optional<BankWebhookLog> existingLog =
                webhookLogRepository.findByProviderAndProviderTxId(PROVIDER_PAYOS, providerTxId);
        if (existingLog.isPresent()) {
            BankWebhookLog dup = existingLog.get();
            return WebhookLogResponse.builder()
                    .id(dup.getId())
                    .provider(dup.getProvider())
                    .providerTxId(dup.getProviderTxId())
                    .transferAmount(dup.getTransferAmount())
                    .transferContent(dup.getTransferContent())
                    .matchedPaymentAttemptId(dup.getMatchedPaymentAttemptId())
                    .matchedOrderId(dup.getMatchedOrderId())
                    .processStatus(WebhookProcessStatus.DUPLICATE_WEBHOOK)
                    .receivedAt(dup.getReceivedAt())
                    .build();
        }

        String content = StringUtils.hasText(verified.description())
                ? verified.description().trim()
                : String.valueOf(verified.payosOrderCode());

        PaymentService.WebhookSettlementOutcome outcome = paymentService.processVerifiedGatewayPayment(
                verified.payosOrderCode(),
                content,
                verified.amount(),
                providerTxId,
                verified.payerName()
        );

        Map<String, Object> rawMap = objectMapper.convertValue(
                webhookPayload,
                new TypeReference<Map<String, Object>>() {
                }
        );

        BankWebhookLog saved = webhookLogRepository.save(BankWebhookLog.builder()
                .provider(PROVIDER_PAYOS)
                .providerTxId(providerTxId)
                .transferAmount(verified.amount())
                .transferContent(content)
                .matchedOrderId(outcome.matchedOrderId())
                .matchedPaymentAttemptId(outcome.matchedAttemptId())
                .processStatus(outcome.processStatus())
                .rawPayload(rawMap)
                .build());

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<WebhookLogResponse> listWebhookLogs(WebhookProcessStatus processStatus, int page, int size) {
        Pageable pageable = PageableUtils.of(page, size, DEFAULT_SORT);
        Page<BankWebhookLog> logsPage = processStatus != null
                ? webhookLogRepository.findByProcessStatus(processStatus, pageable)
                : webhookLogRepository.findAll(pageable);
        return PageResponse.from(logsPage.map(this::toResponse));
    }

    private WebhookLogResponse toResponse(BankWebhookLog entity) {
        return WebhookLogResponse.builder()
                .id(entity.getId())
                .provider(entity.getProvider())
                .providerTxId(entity.getProviderTxId())
                .transferAmount(entity.getTransferAmount())
                .transferContent(entity.getTransferContent())
                .matchedPaymentAttemptId(entity.getMatchedPaymentAttemptId())
                .matchedOrderId(entity.getMatchedOrderId())
                .processStatus(entity.getProcessStatus())
                .receivedAt(entity.getReceivedAt())
                .build();
    }
}
