package com.pbread.module.catalog.dto.response;

import com.pbread.common.constant.ProductKind;
import com.pbread.common.constant.ProductStatus;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Builder
public class ProductResponse {

    private final UUID id;
    private final UUID categoryId;
    private final String categoryName;
    private final String sku;
    private final String name;
    private final ProductKind productKind;
    private final String unit;
    private final BigDecimal sellPrice;
    private final BigDecimal costPrice;
    private final BigDecimal importedQty;
    private final BigDecimal stockQty;
    private final BigDecimal soldQty;
    private final BigDecimal lowStockThreshold;
    private final boolean lowStock;
    private final boolean trackInventory;
    private final ProductStatus status;
    private final Instant createdAt;
    private final Instant updatedAt;
}
