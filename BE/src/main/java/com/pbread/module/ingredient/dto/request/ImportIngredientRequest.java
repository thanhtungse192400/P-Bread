package com.pbread.module.ingredient.dto.request;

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
public class ImportIngredientRequest {

    @NotNull(message = "Import quantity is required")
    @DecimalMin(value = "0.001", message = "Import quantity must be > 0")
    private BigDecimal quantity;

    @NotNull(message = "Total cost is required")
    @DecimalMin(value = "0.00", message = "Total cost must be >= 0")
    private BigDecimal totalCost;

    private Boolean recordExpense = Boolean.TRUE;

    private UUID fundId;

    @Size(max = 300, message = "Note must not exceed 300 characters")
    private String note;
}
