package com.pbread.module.ingredient.service;

import com.pbread.common.response.PageResponse;
import com.pbread.module.ingredient.dto.request.CreateIngredientRequest;
import com.pbread.module.ingredient.dto.request.ImportIngredientRequest;
import com.pbread.module.ingredient.dto.request.RecordIngredientUsageRequest;
import com.pbread.module.ingredient.dto.request.StockCountIngredientRequest;
import com.pbread.module.ingredient.dto.request.UpdateIngredientRequest;
import com.pbread.module.ingredient.dto.response.IngredientMovementResponse;
import com.pbread.module.ingredient.dto.response.IngredientResponse;

import java.util.UUID;

public interface IngredientService {

    PageResponse<IngredientResponse> listIngredients(
            UUID categoryId,
            Boolean lowStockOnly,
            String keyword,
            int page,
            int size
    );

    IngredientResponse getById(UUID id);

    PageResponse<IngredientMovementResponse> listMovements(UUID ingredientId, int page, int size);

    IngredientResponse create(CreateIngredientRequest request);

    IngredientResponse update(UUID id, UpdateIngredientRequest request);

    IngredientResponse importBatch(UUID id, ImportIngredientRequest request);

    IngredientResponse recordStockCount(UUID id, StockCountIngredientRequest request);

    IngredientResponse recordUsage(UUID id, RecordIngredientUsageRequest request);

    void deactivate(UUID id);
}
