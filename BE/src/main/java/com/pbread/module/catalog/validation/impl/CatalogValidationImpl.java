package com.pbread.module.catalog.validation.impl;

import com.pbread.common.constant.CategoryType;
import com.pbread.common.constant.InventoryMovementType;
import com.pbread.common.constant.ProductKind;
import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.DuplicateResourceException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.catalog.dto.request.AdjustStockRequest;
import com.pbread.module.catalog.dto.request.CreateCategoryRequest;
import com.pbread.module.catalog.dto.request.CreateProductRequest;
import com.pbread.module.catalog.dto.request.UpdateCategoryRequest;
import com.pbread.module.catalog.dto.request.UpdateProductRequest;
import com.pbread.module.catalog.entity.Category;
import com.pbread.module.catalog.entity.Product;
import com.pbread.module.catalog.repository.CategoryRepository;
import com.pbread.module.catalog.repository.ProductRepository;
import com.pbread.module.catalog.validation.CatalogValidation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class CatalogValidationImpl implements CatalogValidation {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @Override
    public void validateCreateCategory(CreateCategoryRequest request) {
        String cleanName = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndType(cleanName, request.getType())) {
            throw new DuplicateResourceException("Category already exists for type " + request.getType() + ": " + cleanName);
        }
    }

    @Override
    public Category validateUpdateCategory(UUID categoryId, UpdateCategoryRequest request) {
        Category existing = validateGetCategory(categoryId);
        String cleanName = request.getName().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndTypeAndIdNot(cleanName, request.getType(), categoryId)) {
            throw new DuplicateResourceException("Category already exists for type " + request.getType() + ": " + cleanName);
        }
        return existing;
    }

    @Override
    public Category validateGetCategory(UUID categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
    }

    @Override
    public Category validateCreateProduct(CreateProductRequest request) {
        String cleanSku = request.getSku().trim();
        if (productRepository.existsBySkuIgnoreCase(cleanSku)) {
            throw new DuplicateResourceException("Product SKU already exists: " + cleanSku);
        }
        Category category = validateGetCategory(request.getCategoryId());
        ensureActiveProductCategory(category, request.getProductKind());
        return category;
    }

    @Override
    public Product validateUpdateProduct(UUID productId, UpdateProductRequest request) {
        Product existing = validateGetProduct(productId);
        String cleanSku = request.getSku().trim();
        if (productRepository.existsBySkuIgnoreCaseAndIdNot(cleanSku, productId)) {
            throw new DuplicateResourceException("Product SKU already exists: " + cleanSku);
        }
        Category category = validateGetCategory(request.getCategoryId());
        ensureActiveProductCategory(category, request.getProductKind());
        existing.setCategory(category);
        return existing;
    }

    @Override
    public Product validateGetProduct(UUID productId) {
        return productRepository.findWithCategoryById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    }

    @Override
    public BigDecimal validateStockAdjustment(Product lockedProduct, AdjustStockRequest request) {
        InventoryMovementType type = request.getMovementType();
        if (type != InventoryMovementType.IMPORT && type != InventoryMovementType.ADJUSTMENT) {
            throw new BusinessValidationException("Manual stock adjustment only supports IMPORT or ADJUSTMENT");
        }

        BigDecimal delta = request.getQuantityDelta();
        if (delta.compareTo(BigDecimal.ZERO) == 0) {
            throw new BusinessValidationException("Quantity delta must not be zero");
        }
        if (type == InventoryMovementType.IMPORT && delta.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessValidationException("IMPORT movement requires a positive quantity delta");
        }

        BigDecimal stockAfter = lockedProduct.getStockQty().add(delta);
        if (stockAfter.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessValidationException("Insufficient stock: adjustment would result in negative stock");
        }
        return stockAfter;
    }

    private void ensureActiveProductCategory(Category category, ProductKind productKind) {
        if (!category.isActive()) {
            throw new BusinessValidationException("Cannot assign product to an inactive category");
        }
        CategoryType expectedType = productKind == ProductKind.MENU_ITEM
                ? CategoryType.MENU_ITEM
                : CategoryType.INGREDIENT;
        if (category.getType() != expectedType) {
            throw new BusinessValidationException(
                    "Category type " + category.getType() + " does not match product kind " + productKind
            );
        }
    }
}
