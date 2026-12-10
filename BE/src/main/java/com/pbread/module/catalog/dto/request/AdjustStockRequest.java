package com.pbread.module.catalog.dto.request;

import com.pbread.common.constant.InventoryMovementType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
public class AdjustStockRequest {

    @NotNull(message = "Movement type is required")
    private InventoryMovementType movementType;

    @NotNull(message = "Quantity delta is required")
    private BigDecimal quantityDelta;

    @DecimalMin(value = "0.00", message = "Unit cost must be >= 0")
    private BigDecimal unitCost;

    @Size(max = 300, message = "Note must not exceed 300 characters")
    private String note;
}
