package com.pbread.module.report.dto.response;

import com.pbread.module.catalog.dto.response.ProductResponse;
import com.pbread.module.ingredient.dto.response.IngredientResponse;
import com.pbread.module.ledger.dto.response.FundResponse;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Getter
@Builder
public class DashboardReportResponse {

    @Getter
    @Builder
    public static class ChannelRevenueSummary {
        private final String channelCode;
        private final String channelName;
        private final long orderCount;
        private final BigDecimal grossAmount;
        private final BigDecimal commissionFee;
        private final BigDecimal netAmount;
    }

    private final LocalDate fromDate;
    private final LocalDate toDate;
    private final String timezone;
    private final long paidOrderCount;
    private final BigDecimal grossOrderRevenue;
    private final BigDecimal totalPlatformCommission;
    private final BigDecimal netOrderRevenue;
    private final BigDecimal totalCashflowIncome;
    private final BigDecimal totalCashflowExpense;
    private final BigDecimal estimatedNetProfit;
    private final long paymentAttentionCount;
    private final long webhookAttentionCount;
    private final List<FundResponse> funds;
    private final List<ChannelRevenueSummary> revenueByChannel;
    private final List<ProductResponse> lowStockProducts;
    private final List<IngredientResponse> lowStockIngredients;
}
