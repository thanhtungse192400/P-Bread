package com.pbread.module.catalog.service;

import com.pbread.common.constant.ProductKind;
import com.pbread.common.constant.ProductStatus;
import com.pbread.common.response.PageResponse;
import com.pbread.module.catalog.dto.request.AdjustStockRequest;
import com.pbread.module.catalog.dto.request.CreateProductRequest;
import com.pbread.module.catalog.dto.request.UpdateProductRequest;
import com.pbread.module.catalog.dto.response.ProductResponse;

import java.util.UUID;

public interface ProductService {

    PageResponse<ProductResponse> listProducts(
            UUID categoryId,
            ProductKind productKind,
            ProductStatus status,
            Boolean lowStockOnly,
            String keyword,
            int page,
            int size
    );

    ProductResponse getById(UUID id);

    ProductResponse create(CreateProductRequest request);

    ProductResponse update(UUID id, UpdateProductRequest request);

    ProductResponse adjustStock(UUID id, AdjustStockRequest request);

    void deactivate(UUID id);
}
