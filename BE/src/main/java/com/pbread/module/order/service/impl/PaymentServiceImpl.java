package com.pbread.module.order.service.impl;

import com.pbread.common.constant.*;
import com.pbread.common.util.PayosOrderCodeGenerator;
import com.pbread.common.util.ReferenceCodeGenerator;
import com.pbread.config.PayosProperties;
import com.pbread.config.SecurityContextHelper;
import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.catalog.entity.InventoryMovement;
import com.pbread.module.catalog.entity.Product;
import com.pbread.module.catalog.repository.InventoryMovementRepository;
import com.pbread.module.catalog.repository.ProductRepository;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.entity.LedgerTransaction;
import com.pbread.module.ledger.repository.FundRepository;
import com.pbread.module.ledger.repository.LedgerTransactionRepository;
import com.pbread.module.order.dto.response.PaymentAttemptResponse;
import com.pbread.module.order.entity.Order;
import com.pbread.module.order.entity.OrderItem;
import com.pbread.module.order.entity.PaymentAttempt;
import com.pbread.module.order.mapper.OrderMapper;
import com.pbread.module.order.repository.OrderRepository;
import com.pbread.module.order.repository.PaymentAttemptRepository;
import com.pbread.module.order.service.PaymentService;
import com.pbread.module.order.service.PayosGatewayService;
import com.pbread.module.order.validation.OrderValidation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import vn.payos.model.v2.paymentRequests.PaymentLinkStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentServiceImpl implements PaymentService {

    private static final Pattern PB_REF_PATTERN = Pattern.compile("(PB[0-9A-F]{14})");
    private static final long MIN_AUTO_POLL_INTERVAL_SECONDS = 5L;

    private final OrderRepository orderRepository;
    private final PaymentAttemptRepository paymentAttemptRepository;
    private final ProductRepository productRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final FundRepository fundRepository;
    private final LedgerTransactionRepository ledgerRepository;
    private final OrderValidation orderValidation;
    private final PayosGatewayService payosGatewayService;
    private final PayosProperties payosProperties;
    private final OrderMapper orderMapper;
    private final PlatformTransactionManager transactionManager;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentAttemptResponse initiatePayment(
            UUID orderId,
            UUID idempotencyKey,
            PaymentType requestedPaymentType
    ) {
        if (idempotencyKey == null) {
            throw new BusinessValidationException("Header Idempotency-Key (UUID) is required");
        }
        UUID actorId = SecurityContextHelper.getCurrentUserId();

        // 1. Lock Order first (Strict Lock Ordering: orders -> payment_attempts -> products -> funds)
        Order lockedOrder = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));

        // 2. Idempotency check: same key returns exact same attempt without duplicate gateway calls
        Optional<PaymentAttempt> byKey = paymentAttemptRepository.findByIdempotencyKey(idempotencyKey);
        if (byKey.isPresent()) {
            PaymentAttempt existing = byKey.get();
            orderValidation.validateIdempotencyKeyOwnership(existing, orderId);
            PaymentAttempt lockedExisting = paymentAttemptRepository.findByIdForUpdate(existing.getId())
                    .orElse(existing);
            reconcileActiveQrAttemptIfNeeded(lockedOrder, lockedExisting, false, actorId);
            return orderMapper.toPaymentAttemptResponse(lockedExisting);
        }

        orderValidation.validateOrderPayable(lockedOrder);

        PaymentType effectiveType = requestedPaymentType != null ? requestedPaymentType : lockedOrder.getPaymentType();
        Instant now = Instant.now();

        // 3. Check if an active AWAITING_PAYMENT / INITIATED attempt already exists on this order
        Optional<PaymentAttempt> activeOpt = paymentAttemptRepository.findFirstByOrderIdAndStatusIn(
                orderId,
                List.of(PaymentAttemptStatus.INITIATED, PaymentAttemptStatus.AWAITING_PAYMENT)
        );
        if (activeOpt.isPresent()) {
            PaymentAttempt lockedActive = paymentAttemptRepository.findByIdForUpdate(activeOpt.get().getId())
                    .orElseThrow();
            reconcileActiveQrAttemptIfNeeded(lockedOrder, lockedActive, true, actorId);

            // If reconciliation discovered the customer already paid on PayOS during a network drop!
            if (lockedOrder.getPaymentStatus() == OrderPaymentStatus.PAID
                    || lockedOrder.getPaymentStatus() == OrderPaymentStatus.OVERPAID) {
                return orderMapper.toPaymentAttemptResponse(lockedActive);
            }

            // Still awaiting QR within 5-minute window
            if (lockedActive.getStatus() == PaymentAttemptStatus.AWAITING_PAYMENT) {
                if (effectiveType == PaymentType.BANK_QR) {
                    // Return the already-open QR attempt rather than creating two concurrent QR links for 1 order
                    return orderMapper.toPaymentAttemptResponse(lockedActive);
                }
                // Admin switched payment method (e.g. BANK_QR -> CASH): cancel old PayOS link first
                if (lockedActive.getPayosOrderCode() != null) {
                    payosGatewayService.cancelPaymentLinkQuietly(
                            lockedActive.getPayosOrderCode(),
                            "Switched payment method to " + effectiveType
                    );
                }
                lockedActive.setStatus(PaymentAttemptStatus.CANCELLED);
                paymentAttemptRepository.saveAndFlush(lockedActive);
            }
        }

        lockedOrder.setPaymentType(effectiveType);

        // 4A. PayOS BANK_QR flow (5-minute TTL + countdown)
        if (effectiveType == PaymentType.BANK_QR) {
            long payosOrderCode = PayosOrderCodeGenerator.nextOrderCode();
            String paymentRef = ReferenceCodeGenerator.generate("PB");
            Instant expiresAt = now.plusSeconds(payosProperties.getQrTtlSeconds());

            PayosGatewayService.CreatedPayosLink link = payosGatewayService.createPaymentLink(
                    payosOrderCode,
                    lockedOrder.getNetAmount(),
                    paymentRef,
                    expiresAt
            );

            PaymentAttempt qrAttempt = PaymentAttempt.builder()
                    .order(lockedOrder)
                    .idempotencyKey(idempotencyKey)
                    .paymentReference(paymentRef)
                    .payosOrderCode(link.payosOrderCode())
                    .payosPaymentLinkId(link.paymentLinkId())
                    .checkoutUrl(link.checkoutUrl())
                    .qrPayload(link.qrCode())
                    .paymentType(PaymentType.BANK_QR)
                    .payerRole(UserRole.USER)
                    .expectedAmount(lockedOrder.getNetAmount())
                    .receivedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .status(PaymentAttemptStatus.AWAITING_PAYMENT)
                    .reconcileStatus(ReconcileStatus.NONE)
                    .expiresAt(expiresAt)
                    .createdBy(actorId)
                    .build();

            lockedOrder.setPaymentStatus(OrderPaymentStatus.PENDING);
            orderRepository.save(lockedOrder);
            PaymentAttempt savedAttempt = paymentAttemptRepository.save(qrAttempt);
            return orderMapper.toPaymentAttemptResponse(savedAttempt);
        }

        // 4B. Instant settlement flow (CASH, APP_PREPAID, APP_COD)
        UserRole payerRole = effectiveType == PaymentType.APP_PREPAID ? UserRole.USER : UserRole.ADMIN;
        PaymentAttempt instantAttempt = PaymentAttempt.builder()
                .order(lockedOrder)
                .idempotencyKey(idempotencyKey)
                .paymentReference(ReferenceCodeGenerator.generate("PB"))
                .paymentType(effectiveType)
                .payerRole(payerRole)
                .expectedAmount(lockedOrder.getNetAmount())
                .receivedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .status(PaymentAttemptStatus.INITIATED)
                .reconcileStatus(ReconcileStatus.NONE)
                .createdBy(actorId)
                .build();

        PaymentAttempt savedInstant = paymentAttemptRepository.save(instantAttempt);
        settleLockedOrderAndAttempt(
                lockedOrder,
                savedInstant,
                lockedOrder.getNetAmount(),
                null,
                null,
                ReconcileStatus.NONE,
                true,
                actorId
        );
        return orderMapper.toPaymentAttemptResponse(savedInstant);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PaymentAttemptResponse checkPaymentStatus(UUID attemptId, boolean forceGatewayRefresh) {
        PaymentAttempt snapshot = paymentAttemptRepository.findWithOrderById(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment attempt not found: " + attemptId));

        if (snapshot.getStatus() != PaymentAttemptStatus.AWAITING_PAYMENT) {
            return orderMapper.toPaymentAttemptResponse(snapshot);
        }

        // Strict Lock Ordering: orders -> payment_attempts
        Order lockedOrder = orderRepository.findByIdForUpdate(snapshot.getOrder().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        PaymentAttempt lockedAttempt = paymentAttemptRepository.findByIdForUpdate(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment attempt not found"));

        UUID actorId = lockedOrder.getCreatedBy();
        reconcileActiveQrAttemptIfNeeded(lockedOrder, lockedAttempt, forceGatewayRefresh, actorId);
        return orderMapper.toPaymentAttemptResponse(lockedAttempt);
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentAttemptResponse getActiveQrForDisplay() {
        Optional<PaymentAttempt> activeOpt = paymentAttemptRepository
                .findFirstByPaymentTypeAndStatusInOrderByCreatedAtDesc(
                        PaymentType.BANK_QR,
                        List.of(PaymentAttemptStatus.AWAITING_PAYMENT, PaymentAttemptStatus.INITIATED)
                );
        if (activeOpt.isPresent()) {
            return orderMapper.toPaymentAttemptResponse(activeOpt.get());
        }

        // Keep showing recently PAID confirmation on iPad/2nd screen for 20 seconds
        Instant recentCutoff = Instant.now().minusSeconds(20);
        return paymentAttemptRepository
                .findFirstByPaymentTypeAndStatusInOrderByCreatedAtDesc(
                        PaymentType.BANK_QR,
                        List.of(PaymentAttemptStatus.PAID, PaymentAttemptStatus.OVERPAID)
                )
                .filter(att -> att.getPaidAt() != null && att.getPaidAt().isAfter(recentCutoff))
                .map(orderMapper::toPaymentAttemptResponse)
                .orElse(null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WebhookSettlementOutcome processVerifiedGatewayPayment(
            Long payosOrderCode,
            String paymentReferenceHint,
            BigDecimal transferAmount,
            String bankTxReference,
            String payerName
    ) {
        Optional<PaymentAttempt> candidateOpt = Optional.empty();
        if (payosOrderCode != null) {
            candidateOpt = paymentAttemptRepository.findByPayosOrderCode(payosOrderCode);
        }
        if (candidateOpt.isEmpty() && StringUtils.hasText(paymentReferenceHint)) {
            String extractedRef = extractPbReference(paymentReferenceHint);
            if (extractedRef != null) {
                candidateOpt = paymentAttemptRepository.findByPaymentReferenceIgnoreCase(extractedRef);
            }
        }

        if (candidateOpt.isEmpty()) {
            return new WebhookSettlementOutcome(WebhookProcessStatus.UNMATCHED, null, null);
        }

        UUID orderId = candidateOpt.get().getOrder().getId();
        UUID attemptId = candidateOpt.get().getId();

        // Strict Lock Ordering: orders -> payment_attempts -> products -> funds
        Order lockedOrder = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        PaymentAttempt lockedAttempt = paymentAttemptRepository.findByIdForUpdate(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment attempt not found: " + attemptId));

        String cleanBankRef = StringUtils.hasText(bankTxReference) ? bankTxReference.trim() : null;
        if (cleanBankRef != null && ledgerRepository.existsByExternalRefId(cleanBankRef)) {
            return new WebhookSettlementOutcome(WebhookProcessStatus.DUPLICATE_WEBHOOK, orderId, attemptId);
        }

        // Guard against customer accidentally paying TWICE for the same order!
        if (lockedOrder.getPaymentStatus() == OrderPaymentStatus.PAID
                || lockedOrder.getPaymentStatus() == OrderPaymentStatus.OVERPAID) {
            lockedAttempt.setReconcileStatus(ReconcileStatus.DUPLICATE_PAYMENT);
            paymentAttemptRepository.save(lockedAttempt);
            return new WebhookSettlementOutcome(WebhookProcessStatus.DUPLICATE_PAYMENT_FOR_ORDER, orderId, attemptId);
        }

        BigDecimal cleanAmount = transferAmount.setScale(2, RoundingMode.HALF_UP);
        int amountCmp = cleanAmount.compareTo(lockedAttempt.getExpectedAmount());

        // Underpaid: flag for manual review without marking order PAID
        if (amountCmp < 0) {
            lockedAttempt.setReceivedAmount(lockedAttempt.getReceivedAmount().add(cleanAmount));
            lockedAttempt.setStatus(PaymentAttemptStatus.UNDERPAID);
            lockedAttempt.setReconcileStatus(ReconcileStatus.MANUAL_REVIEW);
            lockedAttempt.setPayerRole(UserRole.USER);
            if (StringUtils.hasText(payerName)) {
                lockedAttempt.setPayerName(payerName.trim());
            }
            paymentAttemptRepository.save(lockedAttempt);
            return new WebhookSettlementOutcome(WebhookProcessStatus.AMOUNT_MISMATCH, orderId, attemptId);
        }

        boolean wasExpiredOrCancelled = lockedAttempt.getStatus() == PaymentAttemptStatus.EXPIRED
                || lockedAttempt.getStatus() == PaymentAttemptStatus.CANCELLED
                || lockedOrder.getPaymentStatus() == OrderPaymentStatus.EXPIRED
                || lockedOrder.getPaymentStatus() == OrderPaymentStatus.CANCELLED;

        ReconcileStatus reconcileStatus = wasExpiredOrCancelled
                ? ReconcileStatus.LATE_PAYMENT_RECEIVED
                : (amountCmp > 0 ? ReconcileStatus.MANUAL_REVIEW : ReconcileStatus.NONE);

        settleLockedOrderAndAttempt(
                lockedOrder,
                lockedAttempt,
                cleanAmount,
                cleanBankRef,
                payerName,
                reconcileStatus,
                false,
                lockedOrder.getCreatedBy()
        );

        WebhookProcessStatus outcome = wasExpiredOrCancelled
                ? WebhookProcessStatus.LATE_PROCESSED
                : WebhookProcessStatus.PROCESSED;
        return new WebhookSettlementOutcome(outcome, orderId, attemptId);
    }

    @Override
    public int sweepExpiredAttempts() {
        List<UUID> expiredIds = paymentAttemptRepository.findExpiredAttemptIds(
                PaymentAttemptStatus.AWAITING_PAYMENT,
                Instant.now()
        );
        if (expiredIds.isEmpty()) {
            return 0;
        }

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        txTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        int processed = 0;
        for (UUID attemptId : expiredIds) {
            try {
                txTemplate.executeWithoutResult(status -> checkPaymentStatus(attemptId, true));
                processed++;
            } catch (Exception ex) {
                log.warn("Failed sweeping expired payment attempt {}: {}", attemptId, ex.getMessage());
            }
        }
        return processed;
    }

    private void reconcileActiveQrAttemptIfNeeded(
            Order lockedOrder,
            PaymentAttempt lockedAttempt,
            boolean forceGatewayQuery,
            UUID actorId
    ) {
        if (lockedAttempt.getStatus() != PaymentAttemptStatus.AWAITING_PAYMENT) {
            return;
        }

        Instant now = Instant.now();
        boolean pastExpiry = lockedAttempt.getExpiresAt() != null && !now.isBefore(lockedAttempt.getExpiresAt());
        boolean dueForPoll = forceGatewayQuery
                || pastExpiry
                || lockedAttempt.getLastCheckedAt() == null
                || Duration.between(lockedAttempt.getLastCheckedAt(), now).getSeconds() >= MIN_AUTO_POLL_INTERVAL_SECONDS;

        if (dueForPoll && lockedAttempt.getPayosOrderCode() != null) {
            lockedAttempt.setLastCheckedAt(now);
            lockedAttempt.setCheckCount(lockedAttempt.getCheckCount() + 1);

            PayosGatewayService.RemotePaymentStatus remote =
                    payosGatewayService.queryPaymentStatus(lockedAttempt.getPayosOrderCode());

            if (remote != null && remote.status() == PaymentLinkStatus.PAID) {
                BigDecimal paidAmount = remote.amountPaid().compareTo(BigDecimal.ZERO) > 0
                        ? remote.amountPaid()
                        : lockedAttempt.getExpectedAmount();
                ReconcileStatus recStatus = pastExpiry ? ReconcileStatus.LATE_PAYMENT_RECEIVED : ReconcileStatus.NONE;
                settleLockedOrderAndAttempt(
                        lockedOrder,
                        lockedAttempt,
                        paidAmount,
                        remote.latestTxReference(),
                        remote.payerName(),
                        recStatus,
                        false,
                        actorId
                );
                return;
            }
        }

        if (pastExpiry) {
            if (lockedAttempt.getPayosOrderCode() != null) {
                payosGatewayService.cancelPaymentLinkQuietly(
                        lockedAttempt.getPayosOrderCode(),
                        "QR expired after 5-minute timeout"
                );
            }
            lockedAttempt.setStatus(PaymentAttemptStatus.EXPIRED);
            paymentAttemptRepository.save(lockedAttempt);

            if (lockedOrder.getPaymentStatus() == OrderPaymentStatus.PENDING) {
                lockedOrder.setPaymentStatus(OrderPaymentStatus.EXPIRED);
                orderRepository.save(lockedOrder);
            }
        } else {
            paymentAttemptRepository.save(lockedAttempt);
        }
    }

    private void settleLockedOrderAndAttempt(
            Order lockedOrder,
            PaymentAttempt lockedAttempt,
            BigDecimal settledAmount,
            String externalRefId,
            String payerName,
            ReconcileStatus reconcileStatus,
            boolean strictStockCheck,
            UUID actorId
    ) {
        if (lockedOrder.getPaymentStatus() == OrderPaymentStatus.PAID
                || lockedOrder.getPaymentStatus() == OrderPaymentStatus.OVERPAID) {
            return;
        }

        // Lock Step 3: Products (ORDER BY id ASC)
        Map<UUID, BigDecimal> qtyByProduct = new LinkedHashMap<>();
        for (OrderItem item : lockedOrder.getItems()) {
            qtyByProduct.merge(item.getProductId(), item.getQuantity(), BigDecimal::add);
        }

        if (!qtyByProduct.isEmpty()) {
            Map<UUID, Product> lockedProducts = productRepository
                    .findAllByIdInOrderByIdAscForUpdate(qtyByProduct.keySet())
                    .stream()
                    .collect(Collectors.toMap(Product::getId, Function.identity()));

            for (Map.Entry<UUID, BigDecimal> entry : qtyByProduct.entrySet()) {
                Product prod = lockedProducts.get(entry.getKey());
                if (prod == null) {
                    throw new ResourceNotFoundException("Product not found during settlement: " + entry.getKey());
                }
                BigDecimal qty = entry.getValue().setScale(3, RoundingMode.HALF_UP);
                if (prod.isTrackInventory()) {
                    if (strictStockCheck && prod.getStockQty().compareTo(qty) < 0) {
                        throw new BusinessValidationException("Insufficient stock for " + prod.getName());
                    }
                    BigDecimal newStock = prod.getStockQty().subtract(qty);
                    if (newStock.compareTo(BigDecimal.ZERO) < 0) {
                        newStock = BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP);
                    }
                    prod.setStockQty(newStock);
                    if (newStock.compareTo(BigDecimal.ZERO) == 0 && prod.getStatus() == ProductStatus.ACTIVE) {
                        prod.setStatus(ProductStatus.OUT_OF_STOCK);
                    }
                    inventoryMovementRepository.save(InventoryMovement.builder()
                            .product(prod)
                            .movementType(InventoryMovementType.SALE)
                            .quantityDelta(qty.negate())
                            .stockAfter(newStock)
                            .refOrderId(lockedOrder.getId())
                            .note("Xuất bán đơn " + lockedOrder.getOrderCode())
                            .createdBy(actorId)
                            .build());
                }
                prod.setSoldQty(prod.getSoldQty().add(qty).setScale(3, RoundingMode.HALF_UP));
                productRepository.save(prod);
            }
        }

        // Lock Step 4: Target Fund
        Fund lockedFund = resolveAndLockTargetFund(lockedOrder, lockedAttempt.getPaymentType());
        BigDecimal cleanAmount = settledAmount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal balanceAfter = lockedFund.getBalance().add(cleanAmount).setScale(2, RoundingMode.HALF_UP);
        lockedFund.setBalance(balanceAfter);
        fundRepository.save(lockedFund);

        Instant now = Instant.now();
        boolean isOverpaid = cleanAmount.compareTo(lockedAttempt.getExpectedAmount()) > 0;

        lockedAttempt.setReceivedAmount(cleanAmount);
        lockedAttempt.setStatus(isOverpaid ? PaymentAttemptStatus.OVERPAID : PaymentAttemptStatus.PAID);
        lockedAttempt.setReconcileStatus(reconcileStatus);
        if (StringUtils.hasText(payerName)) {
            lockedAttempt.setPayerName(payerName.trim());
        }
        lockedAttempt.setPaidAt(now);
        PaymentAttempt savedAttempt = paymentAttemptRepository.save(lockedAttempt);

        lockedOrder.setPaymentStatus(isOverpaid ? OrderPaymentStatus.OVERPAID : OrderPaymentStatus.PAID);
        lockedOrder.setPaidAt(now);
        orderRepository.save(lockedOrder);

        LedgerTransaction incomeTx = LedgerTransaction.builder()
                .txCode(ReferenceCodeGenerator.generate("IN"))
                .txType(LedgerTxType.INCOME)
                .fund(lockedFund)
                .orderId(lockedOrder.getId())
                .paymentAttemptId(savedAttempt.getId())
                .amount(cleanAmount)
                .balanceAfter(balanceAfter)
                .externalRefId(StringUtils.hasText(externalRefId) ? externalRefId.trim() : null)
                .description("Thu đơn hàng " + lockedOrder.getOrderCode() + " (" + lockedAttempt.getPaymentType() + ")")
                .occurredAt(now)
                .createdBy(actorId)
                .deleted(false)
                .build();
        ledgerRepository.save(incomeTx);
    }

    private Fund resolveAndLockTargetFund(Order order, PaymentType paymentType) {
        return switch (paymentType) {
            case CASH, APP_COD -> fundRepository.findByCodeForUpdate("CASH")
                    .orElseThrow(() -> new ResourceNotFoundException("CASH fund not found"));
            case BANK_QR -> fundRepository.findByCodeForUpdate("BANK")
                    .orElseThrow(() -> new ResourceNotFoundException("BANK fund not found"));
            case APP_PREPAID -> fundRepository.findByChannelIdForUpdate(order.getChannel().getId())
                    .orElseGet(() -> fundRepository.findByCodeForUpdate("BANK")
                            .orElseThrow(() -> new ResourceNotFoundException("BANK fund not found")));
        };
    }

    private String extractPbReference(String content) {
        Matcher matcher = PB_REF_PATTERN.matcher(content.toUpperCase(Locale.ROOT));
        return matcher.find() ? matcher.group(1) : null;
    }
}
