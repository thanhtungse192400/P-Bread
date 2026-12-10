package com.pbread.module.order.validation.impl;

import com.pbread.common.constant.ErrorCode;
import com.pbread.common.constant.OrderPaymentStatus;
import com.pbread.common.constant.ProductKind;
import com.pbread.common.constant.ProductStatus;
import com.pbread.exception.AppException;
import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.DuplicateResourceException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.catalog.entity.Product;
import com.pbread.module.channel.entity.SalesChannel;
import com.pbread.module.channel.repository.SalesChannelRepository;
import com.pbread.module.order.dto.request.CreateOrderRequest;
import com.pbread.module.order.entity.Order;
import com.pbread.module.order.entity.PaymentAttempt;
import com.pbread.module.order.repository.OrderRepository;
import com.pbread.module.order.validation.OrderValidation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class OrderValidationImpl implements OrderValidation {

    private final SalesChannelRepository salesChannelRepository;
    private final OrderRepository orderRepository;

    @Override
    public SalesChannel validateChannelAndExternalCode(CreateOrderRequest request) {
        SalesChannel channel = salesChannelRepository.findById(request.getChannelId())
                .orElseThrow(() -> new ResourceNotFoundException("Sales channel not found: " + request.getChannelId()));

        if (!channel.isActive()) {
            throw new BusinessValidationException("Sales channel is inactive: " + channel.getCode());
        }

        String extCode = StringUtils.hasText(request.getExternalOrderCode())
                ? request.getExternalOrderCode().trim()
                : null;

        if (channel.isRequireExternalOrderCode() && extCode == null) {
            throw new BusinessValidationException(
                    "External order code is required for channel " + channel.getName()
            );
        }

        if (extCode != null && orderRepository.existsByChannelIdAndExternalOrderCodeIgnoreCaseAndPaymentStatusNot(
                channel.getId(), extCode, OrderPaymentStatus.CANCELLED)) {
            throw new DuplicateResourceException(
                    "External order code already exists for channel " + channel.getCode() + ": " + extCode
            );
        }

        return channel;
    }

    @Override
    public void validateOrderProductsAndStock(
            Map<UUID, BigDecimal> requestedQtyByProduct,
            Map<UUID, Product> productsById
    ) {
        for (Map.Entry<UUID, BigDecimal> entry : requestedQtyByProduct.entrySet()) {
            Product product = productsById.get(entry.getKey());
            if (product == null) {
                throw new ResourceNotFoundException("Product not found: " + entry.getKey());
            }
            if (product.getProductKind() != ProductKind.MENU_ITEM) {
                throw new BusinessValidationException("Only MENU_ITEM products can be sold in orders: " + product.getName());
            }
            if (product.getStatus() == ProductStatus.INACTIVE) {
                throw new BusinessValidationException("Product is inactive: " + product.getName());
            }
            if (product.isTrackInventory() && product.getStockQty().compareTo(entry.getValue()) < 0) {
                throw new BusinessValidationException(
                        "Insufficient stock for " + product.getName()
                                + " (available: " + product.getStockQty() + ", requested: " + entry.getValue() + ")"
                );
            }
        }
    }

    @Override
    public void validateIdempotencyKeyOwnership(PaymentAttempt existingByKey, UUID targetOrderId) {
        if (!existingByKey.getOrder().getId().equals(targetOrderId)) {
            throw new AppException(
                    ErrorCode.IDEMPOTENCY_CONFLICT,
                    "Idempotency-Key has already been used for a different order"
            );
        }
    }

    @Override
    public void validateOrderPayable(Order lockedOrder) {
        OrderPaymentStatus status = lockedOrder.getPaymentStatus();
        if (status == OrderPaymentStatus.PAID || status == OrderPaymentStatus.OVERPAID) {
            throw new DuplicateResourceException("Order is already paid: " + lockedOrder.getOrderCode());
        }
        if (status == OrderPaymentStatus.CANCELLED) {
            throw new BusinessValidationException("Cannot initiate payment for a cancelled order: " + lockedOrder.getOrderCode());
        }
        if (lockedOrder.getNetAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessValidationException("Order payable amount must be greater than zero");
        }
    }

    @Override
    public void validateOrderCancellable(Order lockedOrder) {
        if (lockedOrder.getPaymentStatus() == OrderPaymentStatus.CANCELLED) {
            throw new BusinessValidationException("Order is already cancelled");
        }
    }
}
