package com.pbread.module.ingredient.validation.impl;

import com.pbread.common.constant.CategoryType;
import com.pbread.common.constant.FundType;
import com.pbread.common.constant.IngredientMovementType;
import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.DuplicateResourceException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.catalog.entity.Category;
import com.pbread.module.catalog.repository.CategoryRepository;
import com.pbread.module.ingredient.dto.request.CreateIngredientRequest;
import com.pbread.module.ingredient.dto.request.RecordIngredientUsageRequest;
import com.pbread.module.ingredient.dto.request.UpdateIngredientRequest;
import com.pbread.module.ingredient.entity.Ingredient;
import com.pbread.module.ingredient.repository.IngredientRepository;
import com.pbread.module.ingredient.validation.IngredientValidation;
import com.pbread.module.ledger.entity.Fund;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class IngredientValidationImpl implements IngredientValidation {

    private final IngredientRepository ingredientRepository;
    private final CategoryRepository categoryRepository;

    @Override
    public Category validateCreate(CreateIngredientRequest request) {
        String cleanName = request.getName().trim();
        String cleanUnit = request.getUnit().trim();
        if (ingredientRepository.existsByNameIgnoreCaseAndUnitIgnoreCase(cleanName, cleanUnit)) {
            throw new DuplicateResourceException(
                    "Ingredient already exists: " + cleanName + " (" + cleanUnit + ")"
            );
        }
        Category category = requireIngredientCategory(request.getCategoryId());
        if (Boolean.TRUE.equals(request.getRecordExpense())) {
            if (request.getInitialQuantity() == null || request.getInitialQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessValidationException("Initial quantity must be > 0 when recording an expense");
            }
            if (request.getTotalCost() == null || request.getTotalCost().compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessValidationException("Total cost must be > 0 when recording an expense");
            }
            if (request.getFundId() == null) {
                throw new BusinessValidationException("Fund ID is required when recording an expense");
            }
        }
        return category;
    }

    @Override
    public Ingredient validateUpdate(UUID ingredientId, UpdateIngredientRequest request) {
        Ingredient existing = validateGet(ingredientId);
        String cleanName = request.getName().trim();
        String cleanUnit = request.getUnit().trim();
        if (ingredientRepository.existsByNameIgnoreCaseAndUnitIgnoreCaseAndIdNot(cleanName, cleanUnit, ingredientId)) {
            throw new DuplicateResourceException(
                    "Ingredient already exists: " + cleanName + " (" + cleanUnit + ")"
            );
        }
        Category category = requireIngredientCategory(request.getCategoryId());
        existing.setCategory(category);
        return existing;
    }

    @Override
    public Ingredient validateGet(UUID ingredientId) {
        return ingredientRepository.findWithCategoryById(ingredientId)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found: " + ingredientId));
    }

    @Override
    public void validateExpenseFund(Fund lockedFund, BigDecimal totalCost) {
        if (!lockedFund.isActive()) {
            throw new BusinessValidationException("Fund is inactive: " + lockedFund.getCode());
        }
        if (lockedFund.getFundType() == FundType.APP_WALLET) {
            throw new BusinessValidationException("Cannot pay ingredient expenses from an APP_WALLET fund");
        }
    }

    @Override
    public void validateUsage(Ingredient lockedIngredient, RecordIngredientUsageRequest request) {
        IngredientMovementType type = request.getMovementType();
        if (type != IngredientMovementType.USAGE && type != IngredientMovementType.WASTE) {
            throw new BusinessValidationException("Usage endpoint only supports USAGE or WASTE movement types");
        }
        if (lockedIngredient.getCurrentQty().compareTo(request.getQuantity()) < 0) {
            throw new BusinessValidationException(
                    "Insufficient ingredient quantity (current: " + lockedIngredient.getCurrentQty()
                            + ", requested: " + request.getQuantity() + ")"
            );
        }
    }

    private Category requireIngredientCategory(UUID categoryId) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
        if (!category.isActive()) {
            throw new BusinessValidationException("Cannot assign ingredient to an inactive category");
        }
        if (category.getType() != CategoryType.INGREDIENT) {
            throw new BusinessValidationException(
                    "Category type " + category.getType() + " does not match INGREDIENT"
            );
        }
        return category;
    }
}
