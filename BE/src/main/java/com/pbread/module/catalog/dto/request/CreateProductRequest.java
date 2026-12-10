package com.pbread.module.catalog.dto.request;

import com.pbread.common.constant.ProductKind;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class CreateProductRequest {

    @NotNull(message = "Category ID is required")
    private UUID categoryId;

    @NotBlank(message = "SKU is required")
    @Size(max = 50, message = "SKU must not exceed 50 characters")
    private String sku;

    @NotBlank(message = "Product name is required")
    @Size(max = 150, message = "Product name must not exceed 150 characters")
    private String name;

    @NotNull(message = "Product kind is required")
    private ProductKind productKind;

    @NotBlank(message = "Unit is required")
    @Size(max = 30, message = "Unit must not exceed 30 characters")
    private String unit;

    @NotNull(message = "Sell price is required")
    @DecimalMin(value = "0.00", message = "Sell price must be >= 0")
    private BigDecimal sellPrice;

    @DecimalMin(value = "0.00", message = "Cost price must be >= 0")
    private BigDecimal costPrice = BigDecimal.ZERO;

    @DecimalMin(value = "0.000", message = "Initial imported quantity must be >= 0")
    private BigDecimal initialImportedQty = BigDecimal.ZERO;

    @DecimalMin(value = "0.000", message = "Low stock threshold must be >= 0")
    private BigDecimal lowStockThreshold = BigDecimal.ZERO;

    private Boolean trackInventory = Boolean.FALSE;
}
