package com.pbread.module.catalog.service.impl;

import com.pbread.common.constant.InventoryMovementType;
import com.pbread.common.constant.ProductKind;
import com.pbread.common.constant.ProductStatus;
import com.pbread.common.response.PageResponse;
import com.pbread.common.util.PageableUtils;
import com.pbread.config.SecurityContextHelper;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.catalog.dto.request.AdjustStockRequest;
import com.pbread.module.catalog.dto.request.CreateProductRequest;
import com.pbread.module.catalog.dto.request.UpdateProductRequest;
import com.pbread.module.catalog.dto.response.ProductResponse;
import com.pbread.module.catalog.entity.Category;
import com.pbread.module.catalog.entity.InventoryMovement;
import com.pbread.module.catalog.entity.Product;
import com.pbread.module.catalog.mapper.CatalogMapper;
import com.pbread.module.catalog.repository.InventoryMovementRepository;
import com.pbread.module.catalog.repository.ProductRepository;
import com.pbread.module.catalog.service.ProductService;
import com.pbread.module.catalog.validation.CatalogValidation;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProductServiceImpl implements ProductService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "createdAt");

    private final ProductRepository productRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final CatalogValidation catalogValidation;
    private final CatalogMapper catalogMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> listProducts(
            UUID categoryId,
            ProductKind productKind,
            ProductStatus status,
            Boolean lowStockOnly,
            String keyword,
            int page,
            int size
    ) {
        Pageable pageable = PageableUtils.of(page, size, DEFAULT_SORT);
        Specification<Product> spec = buildFilterSpec(categoryId, productKind, status, lowStockOnly, keyword);
        Page<ProductResponse> mappedPage = productRepository.findAll(spec, pageable)
                .map(catalogMapper::toProductResponse);
        return PageResponse.from(mappedPage);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getById(UUID id) {
        return catalogMapper.toProductResponse(catalogValidation.validateGetProduct(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductResponse create(CreateProductRequest request) {
        Category category = catalogValidation.validateCreateProduct(request);

        BigDecimal initialQty = scaleQuantity(request.getInitialImportedQty());
        boolean trackInv = Boolean.TRUE.equals(request.getTrackInventory());
        ProductStatus initialStatus = resolveStatusForStock(ProductStatus.ACTIVE, trackInv, initialQty);

        Product product = Product.builder()
                .category(category)
                .sku(request.getSku().trim().toUpperCase(Locale.ROOT))
                .name(request.getName().trim())
                .productKind(request.getProductKind())
                .unit(request.getUnit().trim())
                .sellPrice(scaleMoney(request.getSellPrice()))
                .costPrice(scaleMoney(request.getCostPrice()))
                .importedQty(initialQty)
                .stockQty(initialQty)
                .soldQty(scaleQuantity(BigDecimal.ZERO))
                .lowStockThreshold(scaleQuantity(request.getLowStockThreshold()))
                .trackInventory(trackInv)
                .status(initialStatus)
                .build();

        Product saved = productRepository.save(product);

        if (initialQty.compareTo(BigDecimal.ZERO) > 0) {
            InventoryMovement movement = InventoryMovement.builder()
                    .product(saved)
                    .movementType(InventoryMovementType.IMPORT)
                    .quantityDelta(initialQty)
                    .stockAfter(initialQty)
                    .unitCost(saved.getCostPrice())
                    .note("Initial stock on product creation")
                    .createdBy(SecurityContextHelper.getCurrentUserId())
                    .build();
            inventoryMovementRepository.save(movement);
        }

        return catalogMapper.toProductResponse(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductResponse update(UUID id, UpdateProductRequest request) {
        Product existing = catalogValidation.validateUpdateProduct(id, request);
        existing.setSku(request.getSku().trim().toUpperCase(Locale.ROOT));
        existing.setName(request.getName().trim());
        existing.setProductKind(request.getProductKind());
        existing.setUnit(request.getUnit().trim());
        existing.setSellPrice(scaleMoney(request.getSellPrice()));
        existing.setCostPrice(scaleMoney(request.getCostPrice()));
        existing.setLowStockThreshold(scaleQuantity(request.getLowStockThreshold()));
        existing.setTrackInventory(request.getTrackInventory());
        existing.setStatus(resolveStatusForStock(request.getStatus(), request.getTrackInventory(), existing.getStockQty()));

        return catalogMapper.toProductResponse(productRepository.save(existing));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ProductResponse adjustStock(UUID id, AdjustStockRequest request) {
        Product locked = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + id));

        BigDecimal stockAfter = scaleQuantity(catalogValidation.validateStockAdjustment(locked, request));
        BigDecimal delta = scaleQuantity(request.getQuantityDelta());

        locked.setStockQty(stockAfter);
        if (request.getMovementType() == InventoryMovementType.IMPORT) {
            locked.setImportedQty(scaleQuantity(locked.getImportedQty().add(delta)));
            if (request.getUnitCost() != null) {
                locked.setCostPrice(scaleMoney(request.getUnitCost()));
            }
        }
        locked.setStatus(resolveStatusForStock(locked.getStatus(), locked.isTrackInventory(), stockAfter));

        Product saved = productRepository.save(locked);

        InventoryMovement movement = InventoryMovement.builder()
                .product(saved)
                .movementType(request.getMovementType())
                .quantityDelta(delta)
                .stockAfter(stockAfter)
                .unitCost(request.getUnitCost() != null ? scaleMoney(request.getUnitCost()) : null)
                .note(request.getNote() != null ? request.getNote().trim() : null)
                .createdBy(SecurityContextHelper.getCurrentUserId())
                .build();
        inventoryMovementRepository.save(movement);

        return catalogMapper.toProductResponse(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deactivate(UUID id) {
        Product existing = catalogValidation.validateGetProduct(id);
        existing.setStatus(ProductStatus.INACTIVE);
        productRepository.save(existing);
    }

    private Specification<Product> buildFilterSpec(
            UUID categoryId,
            ProductKind productKind,
            ProductStatus status,
            Boolean lowStockOnly,
            String keyword
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (productKind != null) {
                predicates.add(cb.equal(root.get("productKind"), productKind));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (Boolean.TRUE.equals(lowStockOnly)) {
                predicates.add(cb.isTrue(root.get("trackInventory")));
                predicates.add(cb.lessThanOrEqualTo(root.get("stockQty"), root.get("lowStockThreshold")));
            }
            if (keyword != null && !keyword.trim().isEmpty()) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("sku")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private ProductStatus resolveStatusForStock(ProductStatus requestedStatus, boolean trackInventory, BigDecimal stockQty) {
        if (requestedStatus == ProductStatus.INACTIVE) {
            return ProductStatus.INACTIVE;
        }
        if (!trackInventory) {
            return ProductStatus.ACTIVE;
        }
        return stockQty.compareTo(BigDecimal.ZERO) == 0 ? ProductStatus.OUT_OF_STOCK : ProductStatus.ACTIVE;
    }

    private BigDecimal scaleMoney(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal scaleQuantity(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(3, RoundingMode.HALF_UP);
    }
}
