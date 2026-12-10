package com.pbread.module.order.controller;

import com.pbread.common.constant.OrderPaymentStatus;
import com.pbread.common.constant.PaymentType;
import com.pbread.common.response.ApiResponse;
import com.pbread.common.response.PageResponse;
import com.pbread.module.order.dto.request.CancelOrderRequest;
import com.pbread.module.order.dto.request.CreateOrderRequest;
import com.pbread.module.order.dto.response.OrderResponse;
import com.pbread.module.order.dto.response.PaymentAttemptResponse;
import com.pbread.module.order.service.OrderService;
import com.pbread.module.order.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

// P-Bread orders & receipts HTTP adapter (paginated GET list + Idempotency-Key payment initiation).
@RestController
@RequestMapping("/api/v1/orders")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final PaymentService paymentService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<OrderResponse>>> list(
            @RequestParam(required = false) UUID channelId,
            @RequestParam(required = false) OrderPaymentStatus paymentStatus,
            @RequestParam(required = false) PaymentType paymentType,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                orderService.listOrders(channelId, paymentStatus, paymentType, keyword, from, to, page, size)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<OrderResponse>> getOne(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(orderService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<OrderResponse>> create(
            @RequestHeader(value = "Idempotency-Key", required = false) UUID idempotencyKey,
            @Valid @RequestBody CreateOrderRequest body
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(orderService.createOrder(body, idempotencyKey)));
    }

    @PostMapping("/{id}/payments")
    public ResponseEntity<ApiResponse<PaymentAttemptResponse>> initiatePayment(
            @PathVariable UUID id,
            @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @RequestParam(required = false) PaymentType paymentType
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                paymentService.initiatePayment(id, idempotencyKey, paymentType)
        ));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<OrderResponse>> cancel(
            @PathVariable UUID id,
            @Valid @RequestBody CancelOrderRequest body
    ) {
        return ResponseEntity.ok(ApiResponse.success(orderService.cancelOrder(id, body)));
    }
}
