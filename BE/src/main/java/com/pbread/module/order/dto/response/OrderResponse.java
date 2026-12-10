package com.pbread.module.order.dto.response;

import com.pbread.common.constant.OrderPaymentStatus;
import com.pbread.common.constant.PaymentType;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Builder
public class OrderResponse {

    @Getter
    @Builder
    public static class OrderItemResponse {
        private final UUID id;
        private final UUID productId;
        private final String productName;
        private final String unit;
        private final BigDecimal quantity;
        private final BigDecimal unitPrice;
        private final BigDecimal subtotal;
    }

    private final UUID id;
    private final String orderCode;
    private final String externalOrderCode;
    private final UUID channelId;
    private final String channelCode;
    private final String channelName;
    private final PaymentType paymentType;
    private final BigDecimal grossAmount;
    private final BigDecimal commissionRate;
    private final BigDecimal commissionFee;
    private final BigDecimal netAmount;
    private final OrderPaymentStatus paymentStatus;
    private final String note;
    private final String cancelReason;
    private final UUID createdBy;
    private final Instant paidAt;
    private final Instant createdAt;
    private final List<OrderItemResponse> items;
    private final PaymentAttemptResponse latestPaymentAttempt;
}
