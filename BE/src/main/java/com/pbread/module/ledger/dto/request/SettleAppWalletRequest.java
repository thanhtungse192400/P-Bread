package com.pbread.module.ledger.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class SettleAppWalletRequest {

    @NotNull(message = "Source app wallet fund ID is required")
    private UUID sourceFundId;

    private UUID targetBankFundId;

    @NotNull(message = "Settlement amount is required")
    @DecimalMin(value = "0.01", message = "Settlement amount must be > 0")
    private BigDecimal amount;

    @Size(max = 120, message = "External reference ID must not exceed 120 characters")
    private String externalRefId;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;
}
