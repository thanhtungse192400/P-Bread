package com.pbread.module.order.controller;

import com.pbread.common.response.ApiResponse;
import com.pbread.module.order.dto.response.PaymentAttemptResponse;
import com.pbread.module.order.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

// P-Bread payment attempt status & countdown HTTP adapter.
@RestController
@RequestMapping("/api/v1/payments")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @GetMapping("/active-qr")
    public ResponseEntity<ApiResponse<PaymentAttemptResponse>> getActiveQr() {
        return ResponseEntity.ok(ApiResponse.success(paymentService.getActiveQrForDisplay()));
    }

    @GetMapping("/{attemptId}/status")
    public ResponseEntity<ApiResponse<PaymentAttemptResponse>> checkStatus(
            @PathVariable UUID attemptId,
            @RequestParam(defaultValue = "false") boolean refresh
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                paymentService.checkPaymentStatus(attemptId, refresh)
        ));
    }
}
