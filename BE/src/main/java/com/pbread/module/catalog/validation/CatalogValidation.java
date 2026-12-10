package com.pbread.module.catalog.validation;

import com.pbread.module.catalog.dto.request.AdjustStockRequest;
import com.pbread.module.catalog.dto.request.CreateCategoryRequest;
import com.pbread.module.catalog.dto.request.CreateProductRequest;
import com.pbread.module.catalog.dto.request.UpdateCategoryRequest;
import com.pbread.module.catalog.dto.request.UpdateProductRequest;
import com.pbread.module.catalog.entity.Category;
import com.pbread.module.catalog.entity.Product;

import java.math.BigDecimal;
import java.util.UUID;

public interface CatalogValidation {

    void validateCreateCategory(CreateCategoryRequest request);

    Category validateUpdateCategory(UUID categoryId, UpdateCategoryRequest request);

    Category validateGetCategory(UUID categoryId);

    Category validateCreateProduct(CreateProductRequest request);

    Product validateUpdateProduct(UUID productId, UpdateProductRequest request);

    Product validateGetProduct(UUID productId);

    BigDecimal validateStockAdjustment(Product lockedProduct, AdjustStockRequest request);
}
