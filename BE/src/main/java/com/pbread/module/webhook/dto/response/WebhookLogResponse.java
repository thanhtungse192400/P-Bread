package com.pbread.module.webhook.dto.response;

import com.pbread.common.constant.WebhookProcessStatus;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class WebhookLogResponse {

    private final UUID id;
    private final String provider;
    private final String providerTxId;
    private final BigDecimal transferAmount;
    private final String transferContent;
    private final UUID matchedPaymentAttemptId;
    private final UUID matchedOrderId;
    private final WebhookProcessStatus processStatus;
    private final Instant receivedAt;
}
