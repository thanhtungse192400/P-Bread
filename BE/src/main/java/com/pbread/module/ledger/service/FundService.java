package com.pbread.module.ledger.service;

import com.pbread.module.ledger.dto.request.SettleAppWalletRequest;
import com.pbread.module.ledger.dto.response.FundResponse;
import com.pbread.module.ledger.dto.response.LedgerTransactionResponse;

import java.util.List;

public interface FundService {

    List<FundResponse> listFunds();

    LedgerTransactionResponse settleAppWalletToBank(SettleAppWalletRequest request);
}
