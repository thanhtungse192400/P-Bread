package com.pbread.module.ingredient.dto.response;

import com.pbread.common.constant.IngredientMovementType;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class IngredientMovementResponse {

    private final UUID id;
    private final UUID ingredientId;
    private final IngredientMovementType movementType;
    private final BigDecimal quantityDelta;
    private final BigDecimal qtyAfter;
    private final BigDecimal totalCost;
    private final BigDecimal unitCost;
    private final UUID refLedgerId;
    private final String note;
    private final UUID createdBy;
    private final Instant createdAt;
}
