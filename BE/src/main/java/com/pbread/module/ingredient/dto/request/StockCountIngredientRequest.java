package com.pbread.module.ingredient.dto.request;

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
public class StockCountIngredientRequest {

    @NotNull(message = "Actual remaining quantity is required")
    @DecimalMin(value = "0.000", message = "Remaining quantity must be >= 0")
    private BigDecimal actualRemainingQty;

    @Size(max = 300, message = "Note must not exceed 300 characters")
    private String note;
}
