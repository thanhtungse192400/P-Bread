package com.pbread.module.report.service.impl;

import com.pbread.common.constant.*;
import com.pbread.exception.BusinessValidationException;
import com.pbread.module.catalog.dto.response.ProductResponse;
import com.pbread.module.catalog.service.ProductService;
import com.pbread.module.channel.entity.SalesChannel;
import com.pbread.module.ingredient.dto.response.IngredientResponse;
import com.pbread.module.ingredient.service.IngredientService;
import com.pbread.module.ledger.entity.LedgerTransaction;
import com.pbread.module.ledger.repository.LedgerTransactionRepository;
import com.pbread.module.ledger.service.FundService;
import com.pbread.module.order.entity.Order;
import com.pbread.module.order.repository.OrderRepository;
import com.pbread.module.order.repository.PaymentAttemptRepository;
import com.pbread.module.report.dto.response.DashboardReportResponse;
import com.pbread.module.report.dto.response.ProfitAnalyticsResponse;
import com.pbread.module.report.dto.response.ReconciliationResultResponse;
import com.pbread.module.report.service.ReportService;
import com.pbread.module.report.validation.ReportValidation;
import com.pbread.module.webhook.repository.BankWebhookLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final OrderRepository orderRepository;
    private final PaymentAttemptRepository paymentAttemptRepository;
    private final BankWebhookLogRepository webhookLogRepository;
    private final LedgerTransactionRepository ledgerRepository;
    private final FundService fundService;
    private final ProductService productService;
    private final IngredientService ingredientService;
    private final ReportValidation reportValidation;

    @Override
    @Transactional(readOnly = true)
    public DashboardReportResponse getDashboard(LocalDate fromDate, LocalDate toDate) {
        LocalDate todayVn = LocalDate.now(VN_ZONE);
        LocalDate effectiveFrom = fromDate != null ? fromDate : todayVn;
        LocalDate effectiveTo = toDate != null ? toDate : todayVn;
        reportValidation.validateDateRange(effectiveFrom, effectiveTo);

        Instant startInstant = effectiveFrom.atStartOfDay(VN_ZONE).toInstant();
        Instant endExclusive = effectiveTo.plusDays(1).atStartOfDay(VN_ZONE).toInstant();

        List<Order> paidOrders = orderRepository.findByPaymentStatusInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                List.of(OrderPaymentStatus.PAID, OrderPaymentStatus.OVERPAID),
                startInstant,
                endExclusive
        );

        BigDecimal grossOrderRevenue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalCommission = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal netOrderRevenue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        Map<String, ChannelAccumulator> byChannel = new LinkedHashMap<>();
        for (Order order : paidOrders) {
            grossOrderRevenue = grossOrderRevenue.add(order.getGrossAmount());
            totalCommission = totalCommission.add(order.getCommissionFee());
            netOrderRevenue = netOrderRevenue.add(order.getNetAmount());

            String code = order.getChannel().getCode();
            ChannelAccumulator acc = byChannel.computeIfAbsent(
                    code,
                    k -> new ChannelAccumulator(code, order.getChannel().getName())
            );
            acc.add(order.getGrossAmount(), order.getCommissionFee(), order.getNetAmount());
        }

        BigDecimal cashflowIncome = ledgerRepository.sumAmountByTypeAndPeriod(
                LedgerTxType.INCOME, startInstant, endExclusive
        ).setScale(2, RoundingMode.HALF_UP);
        BigDecimal cashflowExpense = ledgerRepository.sumAmountByTypeAndPeriod(
                LedgerTxType.EXPENSE, startInstant, endExclusive
        ).setScale(2, RoundingMode.HALF_UP);
        // Reversed INCOME/EXPENSE rows already have deleted=true, so net profit is simply INCOME - EXPENSE.
        // TRANSFER_SETTLEMENT is excluded so app wallet payouts never double-count revenue.
        BigDecimal estimatedProfit = cashflowIncome.subtract(cashflowExpense)
                .setScale(2, RoundingMode.HALF_UP);

        long paymentAlerts = paymentAttemptRepository.countByReconcileStatusIn(
                List.of(ReconcileStatus.LATE_PAYMENT_RECEIVED, ReconcileStatus.DUPLICATE_PAYMENT, ReconcileStatus.MANUAL_REVIEW)
        );
        long webhookAlerts = webhookLogRepository.countByProcessStatusIn(
                List.of(
                        WebhookProcessStatus.DUPLICATE_PAYMENT_FOR_ORDER,
                        WebhookProcessStatus.UNMATCHED,
                        WebhookProcessStatus.AMOUNT_MISMATCH,
                        WebhookProcessStatus.FAILED
                )
        );

        List<ProductResponse> lowStock = productService
                .listProducts(null, null, null, true, null, 0, 50)
                .getItems();
        List<IngredientResponse> lowStockIngredients = ingredientService
                .listIngredients(null, true, null, 0, 50)
                .getItems();

        List<DashboardReportResponse.ChannelRevenueSummary> channelSummaries = byChannel.values().stream()
                .map(ChannelAccumulator::toSummary)
                .toList();

        return DashboardReportResponse.builder()
                .fromDate(effectiveFrom)
                .toDate(effectiveTo)
                .timezone(VN_ZONE.getId())
                .paidOrderCount(paidOrders.size())
                .grossOrderRevenue(grossOrderRevenue)
                .totalPlatformCommission(totalCommission)
                .netOrderRevenue(netOrderRevenue)
                .totalCashflowIncome(cashflowIncome)
                .totalCashflowExpense(cashflowExpense)
                .estimatedNetProfit(estimatedProfit)
                .paymentAttentionCount(paymentAlerts)
                .webhookAttentionCount(webhookAlerts)
                .funds(fundService.listFunds())
                .revenueByChannel(channelSummaries)
                .lowStockProducts(lowStock)
                .lowStockIngredients(lowStockIngredients)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ProfitAnalyticsResponse getProfitAnalytics(String granularity, LocalDate fromDate, LocalDate toDate) {
        String mode = granularity == null ? "WEEK" : granularity.trim().toUpperCase(Locale.ROOT);
        LocalDate todayVn = LocalDate.now(VN_ZONE);

        LocalDate effectiveFrom;
        LocalDate effectiveTo = toDate != null ? toDate : todayVn;
        if (fromDate != null) {
            effectiveFrom = fromDate;
        } else {
            effectiveFrom = switch (mode) {
                case "MONTH" -> todayVn.minusDays(29);
                case "YEAR" -> todayVn.withDayOfYear(1);
                default -> todayVn.minusDays(6);
            };
        }
        reportValidation.validateDateRange(effectiveFrom, effectiveTo);

        Instant startInstant = effectiveFrom.atStartOfDay(VN_ZONE).toInstant();
        Instant endExclusive = effectiveTo.plusDays(1).atStartOfDay(VN_ZONE).toInstant();

        List<LedgerTransaction> ledgerRows = ledgerRepository
                .findByDeletedFalseAndTxTypeInAndOccurredAtGreaterThanEqualAndOccurredAtLessThan(
                        List.of(LedgerTxType.INCOME, LedgerTxType.EXPENSE),
                        startInstant,
                        endExclusive
                );

        List<Order> paidOrders = orderRepository
                .findByPaymentStatusInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        List.of(OrderPaymentStatus.PAID, OrderPaymentStatus.OVERPAID),
                        startInstant,
                        endExclusive
                );

        boolean monthlyBuckets = "YEAR".equals(mode);
        Map<LocalDate, BucketAccumulator> buckets = new LinkedHashMap<>();

        if (monthlyBuckets) {
            YearMonth ymStart = YearMonth.from(effectiveFrom);
            YearMonth ymEnd = YearMonth.from(effectiveTo);
            for (YearMonth ym = ymStart; !ym.isAfter(ymEnd); ym = ym.plusMonths(1)) {
                LocalDate key = ym.atDay(1);
                buckets.put(key, new BucketAccumulator("T" + ym.getMonthValue() + "/" + ym.getYear(), key));
            }
        } else {
            DateTimeFormatter dayFmt = DateTimeFormatter.ofPattern("dd/MM");
            for (LocalDate d = effectiveFrom; !d.isAfter(effectiveTo); d = d.plusDays(1)) {
                buckets.put(d, new BucketAccumulator(d.format(dayFmt), d));
            }
        }

        BigDecimal totalIncome = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalExpense = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (LedgerTransaction tx : ledgerRows) {
            LocalDate vnDate = tx.getOccurredAt().atZone(VN_ZONE).toLocalDate();
            LocalDate key = monthlyBuckets ? vnDate.withDayOfMonth(1) : vnDate;
            BucketAccumulator acc = buckets.get(key);
            if (tx.getTxType() == LedgerTxType.INCOME) {
                totalIncome = totalIncome.add(tx.getAmount());
                if (acc != null) acc.income = acc.income.add(tx.getAmount());
            } else if (tx.getTxType() == LedgerTxType.EXPENSE) {
                totalExpense = totalExpense.add(tx.getAmount());
                if (acc != null) acc.expense = acc.expense.add(tx.getAmount());
            }
        }

        BigDecimal totalCommission = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (Order order : paidOrders) {
            totalCommission = totalCommission.add(order.getCommissionFee());
            LocalDate vnDate = order.getCreatedAt().atZone(VN_ZONE).toLocalDate();
            LocalDate key = monthlyBuckets ? vnDate.withDayOfMonth(1) : vnDate;
            BucketAccumulator acc = buckets.get(key);
            if (acc != null) acc.orderCount++;
        }

        BigDecimal netProfit = totalIncome.subtract(totalExpense).setScale(2, RoundingMode.HALF_UP);
        BigDecimal margin = totalIncome.compareTo(BigDecimal.ZERO) > 0
                ? netProfit.multiply(new BigDecimal("100")).divide(totalIncome, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        List<ProfitAnalyticsResponse.ProfitBucket> series = buckets.values().stream()
                .map(BucketAccumulator::toDto)
                .toList();

        return ProfitAnalyticsResponse.builder()
                .granularity(mode)
                .fromDate(effectiveFrom)
                .toDate(effectiveTo)
                .timezone(VN_ZONE.getId())
                .totalIncome(totalIncome)
                .totalExpense(totalExpense)
                .netProfit(netProfit)
                .profitMarginPercent(margin)
                .totalCommission(totalCommission)
                .totalOrders(paidOrders.size())
                .series(series)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ReconciliationResultResponse reconcileChannelCsv(UUID channelId, MultipartFile file) {
        SalesChannel channel = reportValidation.validateReconcileCsvUpload(channelId, file);

        int totalRows = 0;
        int matched = 0;
        List<String> missing = new ArrayList<>();
        List<ReconciliationResultResponse.MismatchItem> mismatches = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String[] parts = trimmed.split("[,;]");
                if (lineNumber == 1 && !Character.isDigit(parts.length > 1 ? parts[1].trim().charAt(0) : 'x')) {
                    // Skip CSV header row (e.g. externalOrderCode,grossAmount,netAmount)
                    continue;
                }
                if (parts.length < 2) {
                    throw new BusinessValidationException("Invalid CSV row at line " + lineNumber + ": expected externalOrderCode,grossAmount[,netAmount]");
                }

                totalRows++;
                String extCode = parts[0].trim();
                BigDecimal csvGross = parseDecimal(parts[1].trim(), lineNumber);
                BigDecimal csvNet = parts.length >= 3 && !parts[2].trim().isEmpty()
                        ? parseDecimal(parts[2].trim(), lineNumber)
                        : null;

                Optional<Order> orderOpt = orderRepository.findByChannelIdAndExternalOrderCodeIgnoreCaseAndPaymentStatusNot(
                        channel.getId(), extCode, OrderPaymentStatus.CANCELLED
                );
                if (orderOpt.isEmpty()) {
                    missing.add(extCode);
                    continue;
                }

                Order order = orderOpt.get();
                boolean grossDiff = order.getGrossAmount().compareTo(csvGross) != 0;
                boolean netDiff = csvNet != null && order.getNetAmount().compareTo(csvNet) != 0;

                if (grossDiff || netDiff) {
                    mismatches.add(ReconciliationResultResponse.MismatchItem.builder()
                            .externalOrderCode(extCode)
                            .csvGrossAmount(csvGross)
                            .systemGrossAmount(order.getGrossAmount())
                            .csvNetAmount(csvNet)
                            .systemNetAmount(order.getNetAmount())
                            .reason(grossDiff ? "Gross amount mismatch" : "Net payout amount mismatch")
                            .build());
                } else {
                    matched++;
                }
            }
        } catch (IOException ex) {
            throw new BusinessValidationException("Failed reading CSV file: " + ex.getMessage());
        }

        return ReconciliationResultResponse.builder()
                .channelCode(channel.getCode())
                .totalCsvRows(totalRows)
                .matchedCount(matched)
                .missingInSystem(missing)
                .amountMismatches(mismatches)
                .build();
    }

    private BigDecimal parseDecimal(String raw, int lineNumber) {
        try {
            return new BigDecimal(raw).setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            throw new BusinessValidationException("Invalid numeric amount '" + raw + "' at CSV line " + lineNumber);
        }
    }

    private static final class ChannelAccumulator {
        private final String code;
        private final String name;
        private long count = 0;
        private BigDecimal gross = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        private BigDecimal fee = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        private BigDecimal net = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        private ChannelAccumulator(String code, String name) {
            this.code = code;
            this.name = name;
        }

        private void add(BigDecimal g, BigDecimal f, BigDecimal n) {
            this.count++;
            this.gross = this.gross.add(g);
            this.fee = this.fee.add(f);
            this.net = this.net.add(n);
        }

        private DashboardReportResponse.ChannelRevenueSummary toSummary() {
            return DashboardReportResponse.ChannelRevenueSummary.builder()
                    .channelCode(code)
                    .channelName(name)
                    .orderCount(count)
                    .grossAmount(gross)
                    .commissionFee(fee)
                    .netAmount(net)
                    .build();
        }
    }

    private static final class BucketAccumulator {
        private final String label;
        private final LocalDate periodStart;
        private BigDecimal income = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        private BigDecimal expense = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        private long orderCount = 0;

        private BucketAccumulator(String label, LocalDate periodStart) {
            this.label = label;
            this.periodStart = periodStart;
        }

        private ProfitAnalyticsResponse.ProfitBucket toDto() {
            return ProfitAnalyticsResponse.ProfitBucket.builder()
                    .label(label)
                    .periodStart(periodStart)
                    .income(income)
                    .expense(expense)
                    .profit(income.subtract(expense).setScale(2, RoundingMode.HALF_UP))
                    .orderCount(orderCount)
                    .build();
        }
    }
}
