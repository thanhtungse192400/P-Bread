package com.pbread.module.order.service.impl;

import com.pbread.common.constant.*;
import com.pbread.common.response.PageResponse;
import com.pbread.common.util.PageableUtils;
import com.pbread.common.util.ReferenceCodeGenerator;
import com.pbread.config.SecurityContextHelper;
import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.catalog.entity.InventoryMovement;
import com.pbread.module.catalog.entity.Product;
import com.pbread.module.catalog.repository.InventoryMovementRepository;
import com.pbread.module.catalog.repository.ProductRepository;
import com.pbread.module.channel.entity.SalesChannel;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.entity.LedgerTransaction;
import com.pbread.module.ledger.repository.FundRepository;
import com.pbread.module.ledger.repository.LedgerTransactionRepository;
import com.pbread.module.order.dto.request.CancelOrderRequest;
import com.pbread.module.order.dto.request.CreateOrderItemRequest;
import com.pbread.module.order.dto.request.CreateOrderRequest;
import com.pbread.module.order.dto.response.OrderResponse;
import com.pbread.module.order.entity.Order;
import com.pbread.module.order.entity.OrderItem;
import com.pbread.module.order.entity.PaymentAttempt;
import com.pbread.module.order.mapper.OrderMapper;
import com.pbread.module.order.repository.OrderRepository;
import com.pbread.module.order.repository.PaymentAttemptRepository;
import com.pbread.module.order.service.OrderService;
import com.pbread.module.order.service.PaymentService;
import com.pbread.module.order.service.PayosGatewayService;
import com.pbread.module.order.validation.OrderValidation;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "createdAt");
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private final OrderRepository orderRepository;
    private final PaymentAttemptRepository paymentAttemptRepository;
    private final ProductRepository productRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final FundRepository fundRepository;
    private final LedgerTransactionRepository ledgerRepository;
    private final OrderValidation orderValidation;
    private final PaymentService paymentService;
    private final PayosGatewayService payosGatewayService;
    private final OrderMapper orderMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> listOrders(
            UUID channelId,
            OrderPaymentStatus paymentStatus,
            PaymentType paymentType,
            String keyword,
            Instant from,
            Instant to,
            int page,
            int size
    ) {
        Pageable pageable = PageableUtils.of(page, size, DEFAULT_SORT);
        Specification<Order> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (channelId != null) {
                predicates.add(cb.equal(root.get("channel").get("id"), channelId));
            }
            if (paymentStatus != null) {
                predicates.add(cb.equal(root.get("paymentStatus"), paymentStatus));
            }
            if (paymentType != null) {
                predicates.add(cb.equal(root.get("paymentType"), paymentType));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), to));
            }
            if (StringUtils.hasText(keyword)) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("orderCode")), pattern),
                        cb.like(cb.lower(root.get("externalOrderCode")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<OrderResponse> mapped = orderRepository.findAll(spec, pageable)
                .map(o -> orderMapper.toOrderResponse(o, null));
        return PageResponse.from(mapped);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse getById(UUID id) {
        Order order = orderRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + id));
        PaymentAttempt latest = paymentAttemptRepository.findByOrderIdOrderByCreatedAtDesc(id)
                .stream()
                .findFirst()
                .orElse(null);
        return orderMapper.toOrderResponse(order, latest);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderResponse createOrder(CreateOrderRequest request, UUID optionalIdempotencyKey) {
        // Fast-path idempotency: if client retries POST /orders with the same Idempotency-Key
        if (optionalIdempotencyKey != null) {
            Optional<PaymentAttempt> existingAttempt = paymentAttemptRepository.findByIdempotencyKey(optionalIdempotencyKey);
            if (existingAttempt.isPresent()) {
                return getById(existingAttempt.get().getOrder().getId());
            }
        }

        SalesChannel channel = orderValidation.validateChannelAndExternalCode(request);

        Map<UUID, BigDecimal> requestedQtyByProduct = new LinkedHashMap<>();
        for (CreateOrderItemRequest item : request.getItems()) {
            requestedQtyByProduct.merge(
                    item.getProductId(),
                    item.getQuantity().setScale(3, RoundingMode.HALF_UP),
                    BigDecimal::add
            );
        }

        Map<UUID, Product> productsById = productRepository.findAllById(requestedQtyByProduct.keySet())
                .stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        orderValidation.validateOrderProductsAndStock(requestedQtyByProduct, productsById);

        PaymentType paymentType = request.getPaymentType() != null
                ? request.getPaymentType()
                : channel.getDefaultPaymentType();

        BigDecimal commissionRate = (request.getOverrideCommissionRate() != null
                ? request.getOverrideCommissionRate()
                : channel.getDefaultCommissionRate()).setScale(2, RoundingMode.HALF_UP);

        Order order = Order.builder()
                .orderCode(ReferenceCodeGenerator.generate("BM"))
                .externalOrderCode(StringUtils.hasText(request.getExternalOrderCode())
                        ? request.getExternalOrderCode().trim()
                        : null)
                .channel(channel)
                .paymentType(paymentType)
                .commissionRate(commissionRate)
                .paymentStatus(OrderPaymentStatus.PENDING)
                .note(StringUtils.hasText(request.getNote()) ? request.getNote().trim() : null)
                .createdBy(SecurityContextHelper.getCurrentUserId())
                .build();

        BigDecimal grossAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (CreateOrderItemRequest reqItem : request.getItems()) {
            Product product = productsById.get(reqItem.getProductId());
            BigDecimal qty = reqItem.getQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal unitPrice = (reqItem.getOverrideUnitPrice() != null
                    ? reqItem.getOverrideUnitPrice()
                    : product.getSellPrice()).setScale(2, RoundingMode.HALF_UP);
            BigDecimal subtotal = unitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
            grossAmount = grossAmount.add(subtotal).setScale(2, RoundingMode.HALF_UP);

            order.addItem(OrderItem.builder()
                    .productId(product.getId())
                    .productNameSnapshot(product.getName())
                    .unitSnapshot(product.getUnit())
                    .quantity(qty)
                    .unitPrice(unitPrice)
                    .subtotal(subtotal)
                    .build());
        }

        BigDecimal commissionFee = grossAmount.multiply(commissionRate)
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal netAmount = grossAmount.subtract(commissionFee).setScale(2, RoundingMode.HALF_UP);

        order.setGrossAmount(grossAmount);
        order.setCommissionFee(commissionFee);
        order.setNetAmount(netAmount);

        Order savedOrder = orderRepository.saveAndFlush(order);

        if (optionalIdempotencyKey != null) {
            paymentService.initiatePayment(savedOrder.getId(), optionalIdempotencyKey, paymentType);
        }

        return getById(savedOrder.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderResponse cancelOrder(UUID id, CancelOrderRequest request) {
        UUID actorId = SecurityContextHelper.getCurrentUserId();

        // Strict Lock Ordering: orders -> payment_attempts -> products (id ASC) -> funds
        Order lockedOrder = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + id));
        orderValidation.validateOrderCancellable(lockedOrder);

        boolean wasSettled = lockedOrder.getPaymentStatus() == OrderPaymentStatus.PAID
                || lockedOrder.getPaymentStatus() == OrderPaymentStatus.OVERPAID;

        List<PaymentAttempt> attempts = paymentAttemptRepository.findByOrderIdOrderByCreatedAtDesc(id);
        for (PaymentAttempt att : attempts) {
            if (att.getStatus() == PaymentAttemptStatus.AWAITING_PAYMENT
                    || att.getStatus() == PaymentAttemptStatus.INITIATED) {
                PaymentAttempt lockedAtt = paymentAttemptRepository.findByIdForUpdate(att.getId()).orElse(att);
                if (lockedAtt.getPayosOrderCode() != null) {
                    payosGatewayService.cancelPaymentLinkQuietly(lockedAtt.getPayosOrderCode(), request.getReason().trim());
                }
                lockedAtt.setStatus(PaymentAttemptStatus.CANCELLED);
                paymentAttemptRepository.save(lockedAtt);
            }
        }

        if (wasSettled) {
            // Restore stock in deterministic product ID order
            Map<UUID, BigDecimal> qtyByProduct = new LinkedHashMap<>();
            for (OrderItem item : lockedOrder.getItems()) {
                qtyByProduct.merge(item.getProductId(), item.getQuantity(), BigDecimal::add);
            }
            if (!qtyByProduct.isEmpty()) {
                List<Product> lockedProducts = productRepository.findAllByIdInOrderByIdAscForUpdate(qtyByProduct.keySet());
                for (Product prod : lockedProducts) {
                    BigDecimal qty = qtyByProduct.get(prod.getId()).setScale(3, RoundingMode.HALF_UP);
                    BigDecimal newSold = prod.getSoldQty().subtract(qty);
                    prod.setSoldQty(newSold.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO.setScale(3, RoundingMode.HALF_UP) : newSold);

                    if (prod.isTrackInventory()) {
                        BigDecimal newStock = prod.getStockQty().add(qty).setScale(3, RoundingMode.HALF_UP);
                        prod.setStockQty(newStock);
                        if (prod.getStatus() == ProductStatus.OUT_OF_STOCK && newStock.compareTo(BigDecimal.ZERO) > 0) {
                            prod.setStatus(ProductStatus.ACTIVE);
                        }
                        inventoryMovementRepository.save(InventoryMovement.builder()
                                .product(prod)
                                .movementType(InventoryMovementType.CANCEL_RESTORE)
                                .quantityDelta(qty)
                                .stockAfter(newStock)
                                .refOrderId(lockedOrder.getId())
                                .note("Hoàn kho do hủy đơn " + lockedOrder.getOrderCode())
                                .createdBy(actorId)
                                .build());
                    }
                    productRepository.save(prod);
                }
            }

            // Reverse order INCOME entry from the exact fund that received it
            Optional<LedgerTransaction> incomeOpt = ledgerRepository
                    .findByOrderIdAndTxTypeAndDeletedFalse(lockedOrder.getId(), LedgerTxType.INCOME);
            if (incomeOpt.isPresent()) {
                LedgerTransaction incomeTx = incomeOpt.get();
                Fund lockedFund = fundRepository.findByIdForUpdate(incomeTx.getFund().getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Fund not found"));
                if (lockedFund.getBalance().compareTo(incomeTx.getAmount()) < 0) {
                    throw new BusinessValidationException(
                            "Insufficient balance in fund " + lockedFund.getCode() + " to refund cancelled order"
                    );
                }
                BigDecimal balanceAfter = lockedFund.getBalance().subtract(incomeTx.getAmount())
                        .setScale(2, RoundingMode.HALF_UP);
                lockedFund.setBalance(balanceAfter);
                fundRepository.save(lockedFund);

                incomeTx.setDeleted(true);
                ledgerRepository.save(incomeTx);

                ledgerRepository.save(LedgerTransaction.builder()
                        .txCode(ReferenceCodeGenerator.generate("RF"))
                        .txType(LedgerTxType.REFUND_REVERSAL)
                        .fund(lockedFund)
                        .orderId(lockedOrder.getId())
                        .paymentAttemptId(incomeTx.getPaymentAttemptId())
                        .amount(incomeTx.getAmount())
                        .balanceAfter(balanceAfter)
                        .description("Hoàn tiền hủy đơn " + lockedOrder.getOrderCode() + ": " + request.getReason().trim())
                        .occurredAt(Instant.now())
                        .createdBy(actorId)
                        .deleted(false)
                        .build());
            }
        }

        lockedOrder.setPaymentStatus(OrderPaymentStatus.CANCELLED);
        lockedOrder.setCancelReason(request.getReason().trim());
        orderRepository.save(lockedOrder);

        return getById(id);
    }
}
