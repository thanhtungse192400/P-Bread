package com.pbread.module.ingredient.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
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
public class CreateIngredientRequest {

    @NotNull(message = "Category ID is required")
    private UUID categoryId;

    @NotBlank(message = "Ingredient name is required")
    @Size(max = 150, message = "Ingredient name must not exceed 150 characters")
    private String name;

    @NotBlank(message = "Unit is required")
    @Size(max = 30, message = "Unit must not exceed 30 characters")
    private String unit;

    @DecimalMin(value = "0.000", message = "Low stock threshold must be >= 0")
    private BigDecimal lowStockThreshold = BigDecimal.ZERO;

    @DecimalMin(value = "0.000", message = "Initial import quantity must be >= 0")
    private BigDecimal initialQuantity = BigDecimal.ZERO;

    @DecimalMin(value = "0.00", message = "Total cost must be >= 0")
    private BigDecimal totalCost = BigDecimal.ZERO;

    private Boolean recordExpense = Boolean.FALSE;

    private UUID fundId;

    @Size(max = 300, message = "Note must not exceed 300 characters")
    private String note;
}
