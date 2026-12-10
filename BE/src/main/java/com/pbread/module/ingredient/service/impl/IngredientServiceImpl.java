package com.pbread.module.ingredient.service.impl;

import com.pbread.common.constant.IngredientMovementType;
import com.pbread.common.constant.LedgerTxType;
import com.pbread.common.response.PageResponse;
import com.pbread.common.util.PageableUtils;
import com.pbread.common.util.ReferenceCodeGenerator;
import com.pbread.config.SecurityContextHelper;
import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.catalog.entity.Category;
import com.pbread.module.ingredient.dto.request.CreateIngredientRequest;
import com.pbread.module.ingredient.dto.request.ImportIngredientRequest;
import com.pbread.module.ingredient.dto.request.RecordIngredientUsageRequest;
import com.pbread.module.ingredient.dto.request.StockCountIngredientRequest;
import com.pbread.module.ingredient.dto.request.UpdateIngredientRequest;
import com.pbread.module.ingredient.dto.response.IngredientMovementResponse;
import com.pbread.module.ingredient.dto.response.IngredientResponse;
import com.pbread.module.ingredient.entity.Ingredient;
import com.pbread.module.ingredient.entity.IngredientMovement;
import com.pbread.module.ingredient.mapper.IngredientMapper;
import com.pbread.module.ingredient.repository.IngredientMovementRepository;
import com.pbread.module.ingredient.repository.IngredientRepository;
import com.pbread.module.ingredient.service.IngredientService;
import com.pbread.module.ingredient.validation.IngredientValidation;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.entity.LedgerTransaction;
import com.pbread.module.ledger.repository.FundRepository;
import com.pbread.module.ledger.repository.LedgerTransactionRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IngredientServiceImpl implements IngredientService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.ASC, "name");
    private static final Sort MOVEMENT_SORT = Sort.by(Sort.Direction.DESC, "createdAt");

    private final IngredientRepository ingredientRepository;
    private final IngredientMovementRepository movementRepository;
    private final FundRepository fundRepository;
    private final LedgerTransactionRepository ledgerRepository;
    private final IngredientValidation ingredientValidation;
    private final IngredientMapper ingredientMapper;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<IngredientResponse> listIngredients(
            UUID categoryId,
            Boolean lowStockOnly,
            String keyword,
            int page,
            int size
    ) {
        Pageable pageable = PageableUtils.of(page, size, DEFAULT_SORT);
        Specification<Ingredient> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("active")));
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (Boolean.TRUE.equals(lowStockOnly)) {
                predicates.add(cb.lessThanOrEqualTo(root.get("currentQty"), root.get("lowStockThreshold")));
            }
            if (StringUtils.hasText(keyword)) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.like(cb.lower(root.get("name")), pattern));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<IngredientResponse> mapped = ingredientRepository.findAll(spec, pageable)
                .map(ingredientMapper::toResponse);
        return PageResponse.from(mapped);
    }

    @Override
    @Transactional(readOnly = true)
    public IngredientResponse getById(UUID id) {
        return ingredientMapper.toResponse(ingredientValidation.validateGet(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<IngredientMovementResponse> listMovements(UUID ingredientId, int page, int size) {
        ingredientValidation.validateGet(ingredientId);
        Pageable pageable = PageableUtils.of(page, size, MOVEMENT_SORT);
        Page<IngredientMovementResponse> mapped = movementRepository.findByIngredientId(ingredientId, pageable)
                .map(ingredientMapper::toMovementResponse);
        return PageResponse.from(mapped);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IngredientResponse create(CreateIngredientRequest request) {
        Category category = ingredientValidation.validateCreate(request);
        UUID actorId = SecurityContextHelper.getCurrentUserId();

        BigDecimal initialQty = scaleQty(request.getInitialQuantity());
        BigDecimal totalCost = scaleMoney(request.getTotalCost());
        BigDecimal unitCost = initialQty.compareTo(BigDecimal.ZERO) > 0 && totalCost.compareTo(BigDecimal.ZERO) > 0
                ? totalCost.divide(initialQty, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        Ingredient entity = Ingredient.builder()
                .category(category)
                .name(request.getName().trim())
                .unit(request.getUnit().trim())
                .currentQty(scaleQty(BigDecimal.ZERO))
                .totalImportedQty(scaleQty(BigDecimal.ZERO))
                .totalUsedQty(scaleQty(BigDecimal.ZERO))
                .totalSpentAmount(scaleMoney(BigDecimal.ZERO))
                .lastUnitCost(unitCost)
                .lowStockThreshold(scaleQty(request.getLowStockThreshold()))
                .active(true)
                .build();

        Ingredient saved = ingredientRepository.saveAndFlush(entity);

        if (initialQty.compareTo(BigDecimal.ZERO) > 0) {
            applyImport(
                    saved,
                    initialQty,
                    totalCost,
                    Boolean.TRUE.equals(request.getRecordExpense()),
                    request.getFundId(),
                    request.getNote(),
                    actorId
            );
        }

        return ingredientMapper.toResponse(saved);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IngredientResponse update(UUID id, UpdateIngredientRequest request) {
        Ingredient existing = ingredientValidation.validateUpdate(id, request);
        existing.setName(request.getName().trim());
        existing.setUnit(request.getUnit().trim());
        existing.setLowStockThreshold(scaleQty(request.getLowStockThreshold()));
        existing.setActive(request.getActive());
        return ingredientMapper.toResponse(ingredientRepository.save(existing));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IngredientResponse importBatch(UUID id, ImportIngredientRequest request) {
        Ingredient locked = ingredientRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found: " + id));
        UUID actorId = SecurityContextHelper.getCurrentUserId();

        applyImport(
                locked,
                scaleQty(request.getQuantity()),
                scaleMoney(request.getTotalCost()),
                Boolean.TRUE.equals(request.getRecordExpense()),
                request.getFundId(),
                request.getNote(),
                actorId
        );
        return ingredientMapper.toResponse(locked);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IngredientResponse recordStockCount(UUID id, StockCountIngredientRequest request) {
        Ingredient locked = ingredientRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found: " + id));
        UUID actorId = SecurityContextHelper.getCurrentUserId();

        BigDecimal remaining = scaleQty(request.getActualRemainingQty());
        BigDecimal delta = remaining.subtract(locked.getCurrentQty()).setScale(3, RoundingMode.HALF_UP);
        if (delta.compareTo(BigDecimal.ZERO) < 0) {
            locked.setTotalUsedQty(locked.getTotalUsedQty().add(delta.abs()).setScale(3, RoundingMode.HALF_UP));
        }
        locked.setCurrentQty(remaining);
        ingredientRepository.save(locked);

        String note = StringUtils.hasText(request.getNote())
                ? request.getNote().trim()
                : "Kiểm kê cuối ngày: còn " + remaining + " " + locked.getUnit();

        movementRepository.save(IngredientMovement.builder()
                .ingredient(locked)
                .movementType(IngredientMovementType.STOCK_COUNT)
                .quantityDelta(delta)
                .qtyAfter(remaining)
                .note(note)
                .createdBy(actorId)
                .build());

        return ingredientMapper.toResponse(locked);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public IngredientResponse recordUsage(UUID id, RecordIngredientUsageRequest request) {
        Ingredient locked = ingredientRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingredient not found: " + id));
        ingredientValidation.validateUsage(locked, request);

        UUID actorId = SecurityContextHelper.getCurrentUserId();
        BigDecimal qty = scaleQty(request.getQuantity());
        BigDecimal qtyAfter = locked.getCurrentQty().subtract(qty).setScale(3, RoundingMode.HALF_UP);

        locked.setCurrentQty(qtyAfter);
        locked.setTotalUsedQty(locked.getTotalUsedQty().add(qty).setScale(3, RoundingMode.HALF_UP));
        ingredientRepository.save(locked);

        IngredientMovementType type = request.getMovementType() != null
                ? request.getMovementType()
                : IngredientMovementType.USAGE;

        movementRepository.save(IngredientMovement.builder()
                .ingredient(locked)
                .movementType(type)
                .quantityDelta(qty.negate())
                .qtyAfter(qtyAfter)
                .note(StringUtils.hasText(request.getNote()) ? request.getNote().trim() : null)
                .createdBy(actorId)
                .build());

        return ingredientMapper.toResponse(locked);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deactivate(UUID id) {
        Ingredient existing = ingredientValidation.validateGet(id);
        existing.setActive(false);
        ingredientRepository.save(existing);
    }

    private void applyImport(
            Ingredient lockedIngredient,
            BigDecimal qty,
            BigDecimal totalCost,
            boolean recordExpense,
            UUID fundId,
            String note,
            UUID actorId
    ) {
        BigDecimal newQty = lockedIngredient.getCurrentQty().add(qty).setScale(3, RoundingMode.HALF_UP);
        BigDecimal newImported = lockedIngredient.getTotalImportedQty().add(qty).setScale(3, RoundingMode.HALF_UP);
        BigDecimal unitCost = qty.compareTo(BigDecimal.ZERO) > 0 && totalCost.compareTo(BigDecimal.ZERO) > 0
                ? totalCost.divide(qty, 2, RoundingMode.HALF_UP)
                : lockedIngredient.getLastUnitCost();

        UUID ledgerId = null;
        if (recordExpense) {
            if (totalCost.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessValidationException("Total cost must be > 0 when recording an expense");
            }
            if (fundId == null) {
                throw new BusinessValidationException("Fund ID is required when recording an expense");
            }
            // Lock order: ingredients -> funds
            Fund lockedFund = fundRepository.findByIdForUpdate(fundId)
                    .orElseThrow(() -> new ResourceNotFoundException("Fund not found: " + fundId));
            ingredientValidation.validateExpenseFund(lockedFund, totalCost);

            BigDecimal balanceAfter = lockedFund.getBalance().subtract(totalCost).setScale(2, RoundingMode.HALF_UP);
            lockedFund.setBalance(balanceAfter);
            fundRepository.save(lockedFund);

            String desc = "Chi nhập " + qty.stripTrailingZeros().toPlainString() + " "
                    + lockedIngredient.getUnit() + " " + lockedIngredient.getName();
            if (StringUtils.hasText(note)) {
                desc = desc + " (" + note.trim() + ")";
            }

            LedgerTransaction expenseTx = ledgerRepository.save(LedgerTransaction.builder()
                    .txCode(ReferenceCodeGenerator.generate("EX"))
                    .txType(LedgerTxType.EXPENSE)
                    .fund(lockedFund)
                    .category(lockedIngredient.getCategory())
                    .amount(totalCost)
                    .balanceAfter(balanceAfter)
                    .description(desc.length() > 500 ? desc.substring(0, 500) : desc)
                    .occurredAt(Instant.now())
                    .createdBy(actorId)
                    .deleted(false)
                    .build());
            ledgerId = expenseTx.getId();
        }

        lockedIngredient.setCurrentQty(newQty);
        lockedIngredient.setTotalImportedQty(newImported);
        lockedIngredient.setTotalSpentAmount(lockedIngredient.getTotalSpentAmount().add(totalCost).setScale(2, RoundingMode.HALF_UP));
        lockedIngredient.setLastUnitCost(unitCost);
        ingredientRepository.save(lockedIngredient);

        movementRepository.save(IngredientMovement.builder()
                .ingredient(lockedIngredient)
                .movementType(IngredientMovementType.IMPORT)
                .quantityDelta(qty)
                .qtyAfter(newQty)
                .totalCost(totalCost)
                .unitCost(unitCost)
                .refLedgerId(ledgerId)
                .note(StringUtils.hasText(note) ? note.trim() : null)
                .createdBy(actorId)
                .build());
    }

    private BigDecimal scaleQty(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(3, RoundingMode.HALF_UP);
    }

    private BigDecimal scaleMoney(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }
}
