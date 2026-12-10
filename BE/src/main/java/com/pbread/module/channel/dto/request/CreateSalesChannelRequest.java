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
public class CreateSalesChannelRequest {

    @NotBlank(message = "Channel code is required")
    @Size(min = 2, max = 40, message = "Channel code must be between 2 and 40 characters")
    @Pattern(regexp = "^[A-Za-z0-9_]+$", message = "Channel code only allows letters, digits, and underscore")
    private String code;

    @NotBlank(message = "Channel name is required")
    @Size(max = 100, message = "Channel name must not exceed 100 characters")
    private String name;

    @DecimalMin(value = "0.00", message = "Commission rate must be >= 0")
    @DecimalMax(value = "100.00", message = "Commission rate must be <= 100")
    private BigDecimal defaultCommissionRate;

    @NotNull(message = "Default payment type is required")
    private PaymentType defaultPaymentType;

    private Boolean requireExternalOrderCode = Boolean.FALSE;

    private Boolean createAppWallet;
}
