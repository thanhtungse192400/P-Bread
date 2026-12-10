package com.pbread.module.report.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Getter
@Builder
public class ProfitAnalyticsResponse {

    @Getter
    @Builder
    public static class ProfitBucket {
        private final String label;
        private final LocalDate periodStart;
        private final BigDecimal income;
        private final BigDecimal expense;
        private final BigDecimal profit;
        private final long orderCount;
    }

    private final String granularity;
    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final String timezone;
    private final BigDecimal totalIncome;
    private final BigDecimal totalExpense;
    private final BigDecimal netProfit;
    private final BigDecimal profitMarginPercent;
    private final BigDecimal totalCommission;
    private final long totalOrders;
    private final List<ProfitBucket> series;
}
