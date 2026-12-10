package com.pbread.module.ledger.controller;

import com.pbread.common.response.ApiResponse;
import com.pbread.module.ledger.dto.request.SettleAppWalletRequest;
import com.pbread.module.ledger.dto.response.FundResponse;
import com.pbread.module.ledger.dto.response.LedgerTransactionResponse;
import com.pbread.module.ledger.service.FundService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// P-Bread 3-fund management & app-wallet settlement adapter (unpaginated funds list).
@RestController
@RequestMapping("/api/v1/funds")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class FundController {

    private final FundService fundService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<FundResponse>>> listFunds() {
        return ResponseEntity.ok(ApiResponse.success(fundService.listFunds()));
    }

    @PostMapping("/settle")
    public ResponseEntity<ApiResponse<LedgerTransactionResponse>> settleAppWallet(
            @Valid @RequestBody SettleAppWalletRequest body
    ) {
        return ResponseEntity.ok(ApiResponse.success(fundService.settleAppWalletToBank(body)));
    }
}
