package com.pbread.module.ingredient.mapper;

import com.pbread.module.ingredient.dto.response.IngredientMovementResponse;
import com.pbread.module.ingredient.dto.response.IngredientResponse;
import com.pbread.module.ingredient.entity.Ingredient;
import com.pbread.module.ingredient.entity.IngredientMovement;
import org.springframework.stereotype.Component;

@Component
public class IngredientMapper {

    public IngredientResponse toResponse(Ingredient entity) {
        boolean isLowStock = entity.isActive()
                && entity.getCurrentQty().compareTo(entity.getLowStockThreshold()) <= 0;

        return IngredientResponse.builder()
                .id(entity.getId())
                .categoryId(entity.getCategory().getId())
                .categoryName(entity.getCategory().getName())
                .name(entity.getName())
                .unit(entity.getUnit())
                .currentQty(entity.getCurrentQty())
                .totalImportedQty(entity.getTotalImportedQty())
                .totalUsedQty(entity.getTotalUsedQty())
                .totalSpentAmount(entity.getTotalSpentAmount())
                .lastUnitCost(entity.getLastUnitCost())
                .lowStockThreshold(entity.getLowStockThreshold())
                .lowStock(isLowStock)
                .active(entity.isActive())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    public IngredientMovementResponse toMovementResponse(IngredientMovement m) {
        return IngredientMovementResponse.builder()
                .id(m.getId())
                .ingredientId(m.getIngredient().getId())
                .movementType(m.getMovementType())
                .quantityDelta(m.getQuantityDelta())
                .qtyAfter(m.getQtyAfter())
                .totalCost(m.getTotalCost())
                .unitCost(m.getUnitCost())
                .refLedgerId(m.getRefLedgerId())
                .note(m.getNote())
                .createdBy(m.getCreatedBy())
                .createdAt(m.getCreatedAt())
                .build();
    }
}
