package com.pbread.module.ledger.service.impl;

import com.pbread.common.constant.InventoryMovementType;
import com.pbread.common.constant.LedgerTxType;
import com.pbread.common.constant.ProductStatus;
import com.pbread.common.response.PageResponse;
import com.pbread.common.util.PageableUtils;
import com.pbread.common.util.ReferenceCodeGenerator;
import com.pbread.config.SecurityContextHelper;
import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.catalog.entity.Category;
import com.pbread.module.catalog.entity.InventoryMovement;
import com.pbread.module.catalog.entity.Product;
import com.pbread.module.catalog.repository.InventoryMovementRepository;
import com.pbread.module.catalog.repository.ProductRepository;
import com.pbread.module.ledger.dto.request.CreateLedgerRequest;
import com.pbread.module.ledger.dto.request.ImportStockItemRequest;
import com.pbread.module.ledger.dto.response.LedgerTransactionResponse;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.entity.LedgerTransaction;
import com.pbread.module.ledger.mapper.LedgerMapper;
import com.pbread.module.ledger.repository.FundRepository;
import com.pbread.module.ledger.repository.LedgerTransactionRepository;
import com.pbread.module.ledger.service.LedgerService;
import com.pbread.module.ledger.validation.LedgerValidation;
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
import java.time.Instant;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LedgerServiceImpl implements LedgerService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.DESC, "occurredAt");

    private final LedgerTransactionRepository ledgerRepository;
    private final FundRepository fundRepository;
    private final ProductRepository productRepository;
    private final InventoryMovementRepository inventoryMovementRepository;
    private final LedgerValidation ledgerValidation;
    private final LedgerMapper ledgerMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<LedgerTransactionResponse> listTransactions(
            UUID fundId,
            LedgerTxType txType,
            UUID categoryId,
            Instant from,
            Instant to,
            int page,
            int size
    ) {
        Pageable pageable = PageableUtils.of(page, size, DEFAULT_SORT);
        Specification<LedgerTransaction> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isFalse(root.get("deleted")));
            if (fundId != null) {
                predicates.add(cb.or(
                        cb.equal(root.get("fund").get("id"), fundId),
                        cb.equal(root.get("targetFund").get("id"), fundId)
                ));
            }
            if (txType != null) {
                predicates.add(cb.equal(root.get("txType"), txType));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("occurredAt"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<LedgerTransactionResponse> mapped = ledgerRepository.findAll(spec, pageable)
                .map(ledgerMapper::toLedgerResponse);
        return PageResponse.from(mapped);
    }

    @Override
    @Transactional(readOnly = true)
    public LedgerTransactionResponse getById(UUID id) {
        LedgerTransaction tx = ledgerRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ledger transaction not found: " + id));
        return ledgerMapper.toLedgerResponse(tx);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LedgerTransactionResponse createManualEntry(CreateLedgerRequest request) {
        UUID actorId = SecurityContextHelper.getCurrentUserId();
        List<ImportStockItemRequest> importItems = request.getImportItems() != null
                ? request.getImportItems()
                : List.of();

        // Lock ordering: products (ORDER BY id ASC) -> fund
        Map<UUID, Product> lockedProducts = Map.of();
        if (!importItems.isEmpty()) {
            Set<UUID> productIds = importItems.stream()
                    .map(ImportStockItemRequest::getProductId)
                    .collect(Collectors.toSet());
            lockedProducts = productRepository.findAllByIdInOrderByIdAscForUpdate(productIds).stream()
                    .collect(Collectors.toMap(Product::getId, Function.identity()));
            for (UUID pid : productIds) {
                if (!lockedProducts.containsKey(pid)) {
                    throw new ResourceNotFoundException("Product to import not found: " + pid);
                }
            }
        }

        Fund lockedFund = fundRepository.findByIdForUpdate(request.getFundId())
                .orElseThrow(() -> new ResourceNotFoundException("Fund not found: " + request.getFundId()));

        Category category = ledgerValidation.validateManualCreate(request, lockedFund);

        BigDecimal amount = request.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal balanceAfter = request.getTxType() == LedgerTxType.INCOME
                ? lockedFund.getBalance().add(amount).setScale(2, RoundingMode.HALF_UP)
                : lockedFund.getBalance().subtract(amount).setScale(2, RoundingMode.HALF_UP);

        lockedFund.setBalance(balanceAfter);
        fundRepository.save(lockedFund);

        LedgerTransaction tx = LedgerTransaction.builder()
                .txCode(ReferenceCodeGenerator.generate("TX"))
                .txType(request.getTxType())
                .fund(lockedFund)
                .category(category)
                .amount(amount)
                .balanceAfter(balanceAfter)
                .description(request.getDescription().trim())
                .occurredAt(request.getOccurredAt() != null ? request.getOccurredAt() : Instant.now())
                .createdBy(actorId)
                .deleted(false)
                .build();

        LedgerTransaction savedTx = ledgerRepository.save(tx);

        for (ImportStockItemRequest item : importItems) {
            Product prod = lockedProducts.get(item.getProductId());
            BigDecimal qty = item.getQuantity().setScale(3, RoundingMode.HALF_UP);
            BigDecimal newStock = prod.getStockQty().add(qty).setScale(3, RoundingMode.HALF_UP);
            BigDecimal newImported = prod.getImportedQty().add(qty).setScale(3, RoundingMode.HALF_UP);

            prod.setStockQty(newStock);
            prod.setImportedQty(newImported);
            if (item.getUnitCost() != null) {
                prod.setCostPrice(item.getUnitCost().setScale(2, RoundingMode.HALF_UP));
            }
            if (prod.getStatus() == ProductStatus.OUT_OF_STOCK && newStock.compareTo(BigDecimal.ZERO) > 0) {
                prod.setStatus(ProductStatus.ACTIVE);
            }
            productRepository.save(prod);

            InventoryMovement movement = InventoryMovement.builder()
                    .product(prod)
                    .movementType(InventoryMovementType.IMPORT)
                    .quantityDelta(qty)
                    .stockAfter(newStock)
                    .unitCost(item.getUnitCost() != null ? item.getUnitCost().setScale(2, RoundingMode.HALF_UP) : prod.getCostPrice())
                    .refLedgerId(savedTx.getId())
                    .note("Nhập hàng theo phiếu chi " + savedTx.getTxCode())
                    .createdBy(actorId)
                    .build();
            inventoryMovementRepository.save(movement);
        }

        return ledgerMapper.toLedgerResponse(savedTx);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LedgerTransactionResponse reverseManualEntry(UUID id, String reason) {
        LedgerTransaction original = ledgerValidation.validateReversal(id);
        Fund lockedFund = fundRepository.findByIdForUpdate(original.getFund().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Fund not found"));

        BigDecimal amount = original.getAmount();
        BigDecimal balanceAfter;
        if (original.getTxType() == LedgerTxType.INCOME) {
            if (lockedFund.getBalance().compareTo(amount) < 0) {
                throw new BusinessValidationException("Insufficient fund balance to reverse this INCOME entry");
            }
            balanceAfter = lockedFund.getBalance().subtract(amount).setScale(2, RoundingMode.HALF_UP);
        } else {
            balanceAfter = lockedFund.getBalance().add(amount).setScale(2, RoundingMode.HALF_UP);
        }

        lockedFund.setBalance(balanceAfter);
        fundRepository.save(lockedFund);

        original.setDeleted(true);
        ledgerRepository.save(original);

        String cleanReason = (reason != null && !reason.trim().isEmpty())
                ? reason.trim()
                : "Đảo bút toán " + original.getTxCode();

        LedgerTransaction reversal = LedgerTransaction.builder()
                .txCode(ReferenceCodeGenerator.generate("RV"))
                .txType(LedgerTxType.REFUND_REVERSAL)
                .fund(lockedFund)
                .category(original.getCategory())
                .amount(amount)
                .balanceAfter(balanceAfter)
                .description(cleanReason)
                .occurredAt(Instant.now())
                .createdBy(SecurityContextHelper.getCurrentUserId())
                .deleted(false)
                .build();

        return ledgerMapper.toLedgerResponse(ledgerRepository.save(reversal));
    }
}
