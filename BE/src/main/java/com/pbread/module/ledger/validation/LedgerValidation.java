package com.pbread.module.ledger.validation;

import com.pbread.module.catalog.entity.Category;
import com.pbread.module.ledger.dto.request.CreateLedgerRequest;
import com.pbread.module.ledger.dto.request.SettleAppWalletRequest;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.entity.LedgerTransaction;

import java.util.UUID;

public interface LedgerValidation {

    Category validateManualCreate(CreateLedgerRequest request, Fund lockedFund);

    void validateSettlement(Fund lockedSource, Fund lockedTarget, SettleAppWalletRequest request);

    LedgerTransaction validateReversal(UUID ledgerId);
}
