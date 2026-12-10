package com.pbread.module.ingredient.validation;

import com.pbread.module.catalog.entity.Category;
import com.pbread.module.ingredient.dto.request.CreateIngredientRequest;
import com.pbread.module.ingredient.dto.request.RecordIngredientUsageRequest;
import com.pbread.module.ingredient.dto.request.UpdateIngredientRequest;
import com.pbread.module.ingredient.entity.Ingredient;
import com.pbread.module.ledger.entity.Fund;

import java.math.BigDecimal;
import java.util.UUID;

public interface IngredientValidation {

    Category validateCreate(CreateIngredientRequest request);

    Ingredient validateUpdate(UUID ingredientId, UpdateIngredientRequest request);

    Ingredient validateGet(UUID ingredientId);

    void validateExpenseFund(Fund lockedFund, BigDecimal totalCost);

    void validateUsage(Ingredient lockedIngredient, RecordIngredientUsageRequest request);
}
