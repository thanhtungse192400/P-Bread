package com.pbread.module.ingredient.dto.request;

import com.pbread.common.constant.IngredientMovementType;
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
public class RecordIngredientUsageRequest {

    private IngredientMovementType movementType = IngredientMovementType.USAGE;

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.001", message = "Quantity must be > 0")
    private BigDecimal quantity;

    @Size(max = 300, message = "Note must not exceed 300 characters")
    private String note;
}
