package com.pbread.module.webhook.controller;

import com.pbread.common.constant.WebhookProcessStatus;
import com.pbread.common.response.ApiResponse;
import com.pbread.common.response.PageResponse;
import com.pbread.module.webhook.dto.response.WebhookLogResponse;
import com.pbread.module.webhook.service.WebhookService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vn.payos.model.webhooks.Webhook;

// P-Bread PayOS webhook callback (HMAC-verified) & paginated audit log endpoint.
@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class PayosWebhookController {

    private final WebhookService webhookService;

    @PostMapping({"/payos", "/bank"})
    @SecurityRequirements
    public ResponseEntity<ApiResponse<WebhookLogResponse>> receivePayosWebhook(@RequestBody Webhook body) {
        return ResponseEntity.ok(ApiResponse.success(webhookService.handlePayosWebhook(body)));
    }

    @GetMapping("/logs")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<WebhookLogResponse>>> listLogs(
            @RequestParam(required = false) WebhookProcessStatus processStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(ApiResponse.success(webhookService.listWebhookLogs(processStatus, page, size)));
    }
}
