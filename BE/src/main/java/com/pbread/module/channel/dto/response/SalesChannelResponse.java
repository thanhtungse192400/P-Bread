package com.pbread.module.channel.dto.response;

import com.pbread.common.constant.PaymentType;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class SalesChannelResponse {

    private final UUID id;
    private final String code;
    private final String name;
    private final BigDecimal defaultCommissionRate;
    private final PaymentType defaultPaymentType;
    private final boolean requireExternalOrderCode;
    private final boolean active;
    private final UUID walletFundId;
    private final String walletFundCode;
    private final Instant createdAt;
    private final Instant updatedAt;
}
