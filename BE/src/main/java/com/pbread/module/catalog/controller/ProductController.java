package com.pbread.module.catalog.controller;

import com.pbread.common.constant.ProductKind;
import com.pbread.common.constant.ProductStatus;
import com.pbread.common.response.ApiResponse;
import com.pbread.common.response.PageResponse;
import com.pbread.module.catalog.dto.request.AdjustStockRequest;
import com.pbread.module.catalog.dto.request.CreateProductRequest;
import com.pbread.module.catalog.dto.request.UpdateProductRequest;
import com.pbread.module.catalog.dto.response.ProductResponse;
import com.pbread.module.catalog.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

// P-Bread menu items & ingredients HTTP adapter (paginated GET list).
@RestController
@RequestMapping("/api/v1/products")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<ProductResponse>>> list(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) ProductKind productKind,
            @RequestParam(required = false) ProductStatus status,
            @RequestParam(required = false) Boolean lowStockOnly,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                productService.listProducts(categoryId, productKind, status, lowStockOnly, keyword, page, size)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProductResponse>> getOne(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(productService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProductResponse>> create(@Valid @RequestBody CreateProductRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(productService.create(body)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ProductResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateProductRequest body
    ) {
        return ResponseEntity.ok(ApiResponse.success(productService.update(id, body)));
    }

    @PostMapping("/{id}/adjust-stock")
    public ResponseEntity<ApiResponse<ProductResponse>> adjustStock(
            @PathVariable UUID id,
            @Valid @RequestBody AdjustStockRequest body
    ) {
        return ResponseEntity.ok(ApiResponse.success(productService.adjustStock(id, body)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deactivate(@PathVariable UUID id) {
        productService.deactivate(id);
        return ResponseEntity.ok(ApiResponse.success("Product deactivated", null));
    }
}
