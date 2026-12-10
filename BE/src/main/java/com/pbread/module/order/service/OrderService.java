package com.pbread.module.order.service;

import com.pbread.common.constant.OrderPaymentStatus;
import com.pbread.common.constant.PaymentType;
import com.pbread.common.response.PageResponse;
import com.pbread.module.order.dto.request.CancelOrderRequest;
import com.pbread.module.order.dto.request.CreateOrderRequest;
import com.pbread.module.order.dto.response.OrderResponse;

import java.time.Instant;
import java.util.UUID;

public interface OrderService {

    PageResponse<OrderResponse> listOrders(
            UUID channelId,
            OrderPaymentStatus paymentStatus,
            PaymentType paymentType,
            String keyword,
            Instant from,
            Instant to,
            int page,
            int size
    );

    OrderResponse getById(UUID id);

    OrderResponse createOrder(CreateOrderRequest request, UUID optionalIdempotencyKey);

    OrderResponse cancelOrder(UUID id, CancelOrderRequest request);
}
