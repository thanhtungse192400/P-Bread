package com.pbread.module.ledger.validation.impl;

import com.pbread.common.constant.CategoryType;
import com.pbread.common.constant.FundType;
import com.pbread.common.constant.LedgerTxType;
import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.DuplicateResourceException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.catalog.entity.Category;
import com.pbread.module.catalog.repository.CategoryRepository;
import com.pbread.module.ledger.dto.request.CreateLedgerRequest;
import com.pbread.module.ledger.dto.request.SettleAppWalletRequest;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.entity.LedgerTransaction;
import com.pbread.module.ledger.repository.LedgerTransactionRepository;
import com.pbread.module.ledger.validation.LedgerValidation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class LedgerValidationImpl implements LedgerValidation {

    private final CategoryRepository categoryRepository;
    private final LedgerTransactionRepository ledgerRepository;

    @Override
    public Category validateManualCreate(CreateLedgerRequest request, Fund lockedFund) {
        if (!lockedFund.isActive()) {
            throw new BusinessValidationException("Target fund is inactive: " + lockedFund.getCode());
        }
        LedgerTxType txType = request.getTxType();
        if (txType != LedgerTxType.INCOME && txType != LedgerTxType.EXPENSE) {
            throw new BusinessValidationException("Manual ledger entry only supports INCOME or EXPENSE");
        }
        if (txType == LedgerTxType.EXPENSE && lockedFund.getBalance().compareTo(request.getAmount()) < 0) {
            throw new BusinessValidationException(
                    "Insufficient balance in fund " + lockedFund.getCode() + " for this expense"
            );
        }
        if (request.getImportItems() != null && !request.getImportItems().isEmpty() && txType != LedgerTxType.EXPENSE) {
            throw new BusinessValidationException("Stock import items can only be attached to an EXPENSE entry");
        }

        if (request.getCategoryId() == null) {
            return null;
        }
        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + request.getCategoryId()));
        CategoryType expected = txType == LedgerTxType.INCOME
                ? CategoryType.INCOME_CATEGORY
                : CategoryType.EXPENSE_CATEGORY;
        if (category.getType() != expected && category.getType() != CategoryType.INGREDIENT) {
            throw new BusinessValidationException("Category type does not match ledger transaction type " + txType);
        }
        return category;
    }

    @Override
    public void validateSettlement(Fund lockedSource, Fund lockedTarget, SettleAppWalletRequest request) {
        if (lockedSource.getId().equals(lockedTarget.getId())) {
            throw new BusinessValidationException("Source and target funds must be different");
        }
        if (lockedSource.getFundType() != FundType.APP_WALLET) {
            throw new BusinessValidationException("Settlement source fund must be an APP_WALLET");
        }
        if (lockedTarget.getFundType() != FundType.BANK) {
            throw new BusinessValidationException("Settlement target fund must be a BANK fund");
        }
        if (lockedSource.getBalance().compareTo(request.getAmount()) < 0) {
            throw new BusinessValidationException(
                    "Insufficient pending balance in " + lockedSource.getCode() + " to settle " + request.getAmount()
            );
        }
        if (request.getExternalRefId() != null && !request.getExternalRefId().trim().isEmpty()) {
            String ref = request.getExternalRefId().trim();
            if (ledgerRepository.existsByExternalRefId(ref)) {
                throw new DuplicateResourceException("Settlement external reference already recorded: " + ref);
            }
        }
    }

    @Override
    public LedgerTransaction validateReversal(UUID ledgerId) {
        LedgerTransaction existing = ledgerRepository.findWithDetailsById(ledgerId)
                .orElseThrow(() -> new ResourceNotFoundException("Ledger transaction not found: " + ledgerId));
        if (existing.isDeleted()) {
            throw new BusinessValidationException("Ledger transaction has already been reversed");
        }
        if (existing.getOrderId() != null) {
            throw new BusinessValidationException("Order-linked ledger entries can only be reversed by cancelling the order");
        }
        if (existing.getTxType() != LedgerTxType.INCOME && existing.getTxType() != LedgerTxType.EXPENSE) {
            throw new BusinessValidationException("Only manual INCOME or EXPENSE entries can be reversed directly");
        }
        return existing;
    }
}
