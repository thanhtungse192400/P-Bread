package com.pbread.module.ingredient.entity;

import com.pbread.common.util.UuidV7Generator;
import com.pbread.module.catalog.entity.Category;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ingredients")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ingredient {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "unit", nullable = false, length = 30)
    private String unit;

    @Builder.Default
    @Column(name = "current_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal currentQty = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "total_imported_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal totalImportedQty = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "total_used_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal totalUsedQty = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "total_spent_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalSpentAmount = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "last_unit_cost", nullable = false, precision = 14, scale = 2)
    private BigDecimal lastUnitCost = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "low_stock_threshold", nullable = false, precision = 12, scale = 3)
    private BigDecimal lowStockThreshold = BigDecimal.ZERO;

    @Builder.Default
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        if (this.id == null) {
            this.id = UuidV7Generator.nextId();
        }
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
