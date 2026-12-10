package com.pbread.module.catalog.mapper;

import com.pbread.module.catalog.dto.response.CategoryResponse;
import com.pbread.module.catalog.dto.response.ProductResponse;
import com.pbread.module.catalog.entity.Category;
import com.pbread.module.catalog.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class CatalogMapper {

    public CategoryResponse toCategoryResponse(Category category) {
        return CategoryResponse.builder()
                .id(category.getId())
                .name(category.getName())
                .type(category.getType())
                .description(category.getDescription())
                .active(category.isActive())
                .createdAt(category.getCreatedAt())
                .updatedAt(category.getUpdatedAt())
                .build();
    }

    public ProductResponse toProductResponse(Product product) {
        boolean isLowStock = product.isTrackInventory()
                && product.getStockQty().compareTo(product.getLowStockThreshold()) <= 0;

        return ProductResponse.builder()
                .id(product.getId())
                .categoryId(product.getCategory().getId())
                .categoryName(product.getCategory().getName())
                .sku(product.getSku())
                .name(product.getName())
                .productKind(product.getProductKind())
                .unit(product.getUnit())
                .sellPrice(product.getSellPrice())
                .costPrice(product.getCostPrice())
                .importedQty(product.getImportedQty())
                .stockQty(product.getStockQty())
                .soldQty(product.getSoldQty())
                .lowStockThreshold(product.getLowStockThreshold())
                .lowStock(isLowStock)
                .trackInventory(product.isTrackInventory())
                .status(product.getStatus())
                .createdAt(product.getCreatedAt())
                .updatedAt(product.getUpdatedAt())
                .build();
    }
}
