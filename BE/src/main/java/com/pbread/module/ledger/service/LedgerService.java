package com.pbread.module.ledger.service;

import com.pbread.common.constant.LedgerTxType;
import com.pbread.common.response.PageResponse;
import com.pbread.module.ledger.dto.request.CreateLedgerRequest;
import com.pbread.module.ledger.dto.response.LedgerTransactionResponse;

import java.time.Instant;
import java.util.UUID;

public interface LedgerService {

    PageResponse<LedgerTransactionResponse> listTransactions(
            UUID fundId,
            LedgerTxType txType,
            UUID categoryId,
            Instant from,
            Instant to,
            int page,
            int size
    );

    LedgerTransactionResponse getById(UUID id);

    LedgerTransactionResponse createManualEntry(CreateLedgerRequest request);

    LedgerTransactionResponse reverseManualEntry(UUID id, String reason);
}
