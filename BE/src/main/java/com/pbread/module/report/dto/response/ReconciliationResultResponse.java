package com.pbread.module.report.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
public class ReconciliationResultResponse {

    @Getter
    @Builder
    public static class MismatchItem {
        private final String externalOrderCode;
        private final BigDecimal csvGrossAmount;
        private final BigDecimal systemGrossAmount;
        private final BigDecimal csvNetAmount;
        private final BigDecimal systemNetAmount;
        private final String reason;
    }

    private final String channelCode;
    private final int totalCsvRows;
    private final int matchedCount;
    private final List<String> missingInSystem;
    private final List<MismatchItem> amountMismatches;
}
