package com.pbread.module.ingredient.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class IngredientResponse {

    private final UUID id;
    private final UUID categoryId;
    private final String categoryName;
    private final String name;
    private final String unit;
    private final BigDecimal currentQty;
    private final BigDecimal totalImportedQty;
    private final BigDecimal totalUsedQty;
    private final BigDecimal totalSpentAmount;
    private final BigDecimal lastUnitCost;
    private final BigDecimal lowStockThreshold;
    private final boolean lowStock;
    private final boolean active;
    private final Instant createdAt;
    private final Instant updatedAt;
}
