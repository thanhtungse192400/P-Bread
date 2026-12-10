package com.pbread.module.order.mapper;

import com.pbread.common.constant.PaymentAttemptStatus;
import com.pbread.module.order.dto.response.OrderResponse;
import com.pbread.module.order.dto.response.PaymentAttemptResponse;
import com.pbread.module.order.entity.Order;
import com.pbread.module.order.entity.OrderItem;
import com.pbread.module.order.entity.PaymentAttempt;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Component
public class OrderMapper {

    public OrderResponse toOrderResponse(Order order, PaymentAttempt latestAttempt) {
        List<OrderResponse.OrderItemResponse> itemDtos = order.getItems() == null
                ? List.of()
                : order.getItems().stream().map(this::toItemResponse).toList();

        return OrderResponse.builder()
                .id(order.getId())
                .orderCode(order.getOrderCode())
                .externalOrderCode(order.getExternalOrderCode())
                .channelId(order.getChannel().getId())
                .channelCode(order.getChannel().getCode())
                .channelName(order.getChannel().getName())
                .paymentType(order.getPaymentType())
                .grossAmount(order.getGrossAmount())
                .commissionRate(order.getCommissionRate())
                .commissionFee(order.getCommissionFee())
                .netAmount(order.getNetAmount())
                .paymentStatus(order.getPaymentStatus())
                .note(order.getNote())
                .cancelReason(order.getCancelReason())
                .createdBy(order.getCreatedBy())
                .paidAt(order.getPaidAt())
                .createdAt(order.getCreatedAt())
                .items(itemDtos)
                .latestPaymentAttempt(latestAttempt != null ? toPaymentAttemptResponse(latestAttempt) : null)
                .build();
    }

    public PaymentAttemptResponse toPaymentAttemptResponse(PaymentAttempt attempt) {
        Instant serverNow = Instant.now();
        long remaining = 0L;
        if (attempt.getStatus() == PaymentAttemptStatus.AWAITING_PAYMENT && attempt.getExpiresAt() != null) {
            remaining = Math.max(0L, Duration.between(serverNow, attempt.getExpiresAt()).getSeconds());
        }

        return PaymentAttemptResponse.builder()
                .id(attempt.getId())
                .orderId(attempt.getOrder().getId())
                .orderCode(attempt.getOrder().getOrderCode())
                .idempotencyKey(attempt.getIdempotencyKey())
                .paymentReference(attempt.getPaymentReference())
                .payosOrderCode(attempt.getPayosOrderCode())
                .payosPaymentLinkId(attempt.getPayosPaymentLinkId())
                .checkoutUrl(attempt.getCheckoutUrl())
                .qrPayload(attempt.getQrPayload())
                .paymentType(attempt.getPaymentType())
                .payerRole(attempt.getPayerRole())
                .payerName(attempt.getPayerName())
                .expectedAmount(attempt.getExpectedAmount())
                .receivedAmount(attempt.getReceivedAmount())
                .status(attempt.getStatus())
                .reconcileStatus(attempt.getReconcileStatus())
                .expiresAt(attempt.getExpiresAt())
                .serverNow(serverNow)
                .remainingSeconds(remaining)
                .lastCheckedAt(attempt.getLastCheckedAt())
                .checkCount(attempt.getCheckCount())
                .paidAt(attempt.getPaidAt())
                .createdAt(attempt.getCreatedAt())
                .build();
    }

    private OrderResponse.OrderItemResponse toItemResponse(OrderItem item) {
        return OrderResponse.OrderItemResponse.builder()
                .id(item.getId())
                .productId(item.getProductId())
                .productName(item.getProductNameSnapshot())
                .unit(item.getUnitSnapshot())
                .quantity(item.getQuantity())
                .unitPrice(item.getUnitPrice())
                .subtotal(item.getSubtotal())
                .build();
    }
}
