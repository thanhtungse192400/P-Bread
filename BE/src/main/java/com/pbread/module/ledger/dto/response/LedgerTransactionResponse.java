package com.pbread.module.ledger.dto.response;

import com.pbread.common.constant.LedgerTxType;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class LedgerTransactionResponse {

    private final UUID id;
    private final String txCode;
    private final LedgerTxType txType;
    private final UUID fundId;
    private final String fundCode;
    private final String fundName;
    private final UUID targetFundId;
    private final String targetFundCode;
    private final UUID orderId;
    private final UUID paymentAttemptId;
    private final UUID categoryId;
    private final String categoryName;
    private final BigDecimal amount;
    private final BigDecimal balanceAfter;
    private final String externalRefId;
    private final String description;
    private final Instant occurredAt;
    private final UUID createdBy;
    private final boolean deleted;
    private final Instant createdAt;
}
