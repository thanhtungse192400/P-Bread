package com.pbread.module.order.dto.request;

import com.pbread.common.constant.PaymentType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class CreateOrderRequest {

    @NotNull(message = "Sales channel ID is required")
    private UUID channelId;

    @Size(max = 80, message = "External order code must not exceed 80 characters")
    private String externalOrderCode;

    private PaymentType paymentType;

    @DecimalMin(value = "0.00", message = "Commission rate must be >= 0")
    @DecimalMax(value = "100.00", message = "Commission rate must be <= 100")
    private BigDecimal overrideCommissionRate;

    @Size(max = 500, message = "Note must not exceed 500 characters")
    private String note;

    @NotEmpty(message = "Order must contain at least one item")
    @Valid
    private List<CreateOrderItemRequest> items;
}
