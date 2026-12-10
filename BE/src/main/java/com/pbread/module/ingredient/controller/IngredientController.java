package com.pbread.module.ingredient.controller;

import com.pbread.common.response.ApiResponse;
import com.pbread.common.response.PageResponse;
import com.pbread.module.ingredient.dto.request.CreateIngredientRequest;
import com.pbread.module.ingredient.dto.request.ImportIngredientRequest;
import com.pbread.module.ingredient.dto.request.RecordIngredientUsageRequest;
import com.pbread.module.ingredient.dto.request.StockCountIngredientRequest;
import com.pbread.module.ingredient.dto.request.UpdateIngredientRequest;
import com.pbread.module.ingredient.dto.response.IngredientMovementResponse;
import com.pbread.module.ingredient.dto.response.IngredientResponse;
import com.pbread.module.ingredient.service.IngredientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

// P-Bread ingredients & purchase expense HTTP adapter (paginated GET lists).
@RestController
@RequestMapping("/api/v1/ingredients")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class IngredientController {

    private final IngredientService ingredientService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<IngredientResponse>>> list(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) Boolean lowStockOnly,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                ingredientService.listIngredients(categoryId, lowStockOnly, keyword, page, size)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<IngredientResponse>> getOne(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(ingredientService.getById(id)));
    }

    @GetMapping("/{id}/movements")
    public ResponseEntity<ApiResponse<PageResponse<IngredientMovementResponse>>> listMovements(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(ingredientService.listMovements(id, page, size)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<IngredientResponse>> create(@Valid @RequestBody CreateIngredientRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(ingredientService.create(body)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<IngredientResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateIngredientRequest body
    ) {
        return ResponseEntity.ok(ApiResponse.success(ingredientService.update(id, body)));
    }

    @PostMapping("/{id}/import")
    public ResponseEntity<ApiResponse<IngredientResponse>> importBatch(
            @PathVariable UUID id,
            @Valid @RequestBody ImportIngredientRequest body
    ) {
        return ResponseEntity.ok(ApiResponse.success(ingredientService.importBatch(id, body)));
    }

    @PostMapping("/{id}/stock-count")
    public ResponseEntity<ApiResponse<IngredientResponse>> stockCount(
            @PathVariable UUID id,
            @Valid @RequestBody StockCountIngredientRequest body
    ) {
        return ResponseEntity.ok(ApiResponse.success(ingredientService.recordStockCount(id, body)));
    }

    @PostMapping("/{id}/usage")
    public ResponseEntity<ApiResponse<IngredientResponse>> recordUsage(
            @PathVariable UUID id,
            @Valid @RequestBody RecordIngredientUsageRequest body
    ) {
        return ResponseEntity.ok(ApiResponse.success(ingredientService.recordUsage(id, body)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deactivate(@PathVariable UUID id) {
        ingredientService.deactivate(id);
        return ResponseEntity.ok(ApiResponse.success("Ingredient deactivated", null));
    }
}
