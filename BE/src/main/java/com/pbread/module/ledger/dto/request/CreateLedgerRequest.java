package com.pbread.module.ledger.dto.request;

import com.pbread.common.constant.LedgerTxType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class CreateLedgerRequest {

    @NotNull(message = "Transaction type is required")
    private LedgerTxType txType;

    @NotNull(message = "Fund ID is required")
    private UUID fundId;

    private UUID categoryId;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be > 0")
    private BigDecimal amount;

    @NotBlank(message = "Description is required")
    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    private Instant occurredAt;

    @Valid
    private List<ImportStockItemRequest> importItems;
}
