package com.pbread.module.ledger.controller;

import com.pbread.common.constant.LedgerTxType;
import com.pbread.common.response.ApiResponse;
import com.pbread.common.response.PageResponse;
import com.pbread.module.ledger.dto.request.CreateLedgerRequest;
import com.pbread.module.ledger.dto.response.LedgerTransactionResponse;
import com.pbread.module.ledger.service.LedgerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

// P-Bread cashflow ledger HTTP adapter (paginated GET list).
@RestController
@RequestMapping("/api/v1/ledger")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class LedgerController {

    private final LedgerService ledgerService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<LedgerTransactionResponse>>> list(
            @RequestParam(required = false) UUID fundId,
            @RequestParam(required = false) LedgerTxType txType,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                ledgerService.listTransactions(fundId, txType, categoryId, from, to, page, size)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<LedgerTransactionResponse>> getOne(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(ledgerService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<LedgerTransactionResponse>> create(@Valid @RequestBody CreateLedgerRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(ledgerService.createManualEntry(body)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<LedgerTransactionResponse>> reverse(
            @PathVariable UUID id,
            @RequestParam(required = false) String reason
    ) {
        return ResponseEntity.ok(ApiResponse.success(ledgerService.reverseManualEntry(id, reason)));
    }
}
