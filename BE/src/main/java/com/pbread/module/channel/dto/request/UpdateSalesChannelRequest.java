package com.pbread.module.channel.dto.request;

import com.pbread.common.constant.PaymentType;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
public class UpdateSalesChannelRequest {

    @NotBlank(message = "Channel name is required")
    @Size(max = 100, message = "Channel name must not exceed 100 characters")
    private String name;

    @DecimalMin(value = "0.00", message = "Commission rate must be >= 0")
    @DecimalMax(value = "100.00", message = "Commission rate must be <= 100")
    private BigDecimal defaultCommissionRate;

    @NotNull(message = "Default payment type is required")
    private PaymentType defaultPaymentType;

    @NotNull(message = "requireExternalOrderCode flag is required")
    private Boolean requireExternalOrderCode;

    @NotNull(message = "Active flag is required")
    private Boolean active;
}
