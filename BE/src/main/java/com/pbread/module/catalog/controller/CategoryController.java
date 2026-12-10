package com.pbread.module.catalog.controller;

import com.pbread.common.constant.CategoryType;
import com.pbread.common.response.ApiResponse;
import com.pbread.module.catalog.dto.request.CreateCategoryRequest;
import com.pbread.module.catalog.dto.request.UpdateCategoryRequest;
import com.pbread.module.catalog.dto.response.CategoryResponse;
import com.pbread.module.catalog.service.CategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

// P-Bread categories HTTP adapter (ADMIN only, unpaginated list for dropdowns).
@RestController
@RequestMapping("/api/v1/categories")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<CategoryResponse>>> list(
            @RequestParam(required = false) CategoryType type,
            @RequestParam(required = false) Boolean activeOnly
    ) {
        return ResponseEntity.ok(ApiResponse.success(categoryService.listCategories(type, activeOnly)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CategoryResponse>> getOne(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(categoryService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<CategoryResponse>> create(@Valid @RequestBody CreateCategoryRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(categoryService.create(body)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CategoryResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateCategoryRequest body
    ) {
        return ResponseEntity.ok(ApiResponse.success(categoryService.update(id, body)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deactivate(@PathVariable UUID id) {
        categoryService.deactivate(id);
        return ResponseEntity.ok(ApiResponse.success("Category deactivated", null));
    }
}
