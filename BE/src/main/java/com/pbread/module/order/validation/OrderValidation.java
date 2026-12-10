package com.pbread.module.order.validation;

import com.pbread.module.catalog.entity.Product;
import com.pbread.module.channel.entity.SalesChannel;
import com.pbread.module.order.dto.request.CreateOrderRequest;
import com.pbread.module.order.entity.Order;
import com.pbread.module.order.entity.PaymentAttempt;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public interface OrderValidation {

    SalesChannel validateChannelAndExternalCode(CreateOrderRequest request);

    void validateOrderProductsAndStock(Map<UUID, BigDecimal> requestedQtyByProduct, Map<UUID, Product> productsById);

    void validateIdempotencyKeyOwnership(PaymentAttempt existingByKey, UUID targetOrderId);

    void validateOrderPayable(Order lockedOrder);

    void validateOrderCancellable(Order lockedOrder);
}
