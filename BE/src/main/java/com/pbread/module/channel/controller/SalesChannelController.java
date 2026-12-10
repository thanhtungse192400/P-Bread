package com.pbread.module.channel.controller;

import com.pbread.common.response.ApiResponse;
import com.pbread.module.channel.dto.request.CreateSalesChannelRequest;
import com.pbread.module.channel.dto.request.UpdateSalesChannelRequest;
import com.pbread.module.channel.dto.response.SalesChannelResponse;
import com.pbread.module.channel.service.SalesChannelService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

// P-Bread sales channels HTTP adapter (ADMIN only, unpaginated list for quick POS/App selection).
@RestController
@RequestMapping("/api/v1/channels")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class SalesChannelController {

    private final SalesChannelService salesChannelService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<SalesChannelResponse>>> list(
            @RequestParam(required = false) Boolean activeOnly
    ) {
        return ResponseEntity.ok(ApiResponse.success(salesChannelService.listChannels(activeOnly)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<SalesChannelResponse>> getOne(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.success(salesChannelService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SalesChannelResponse>> create(@Valid @RequestBody CreateSalesChannelRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(salesChannelService.create(body)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<SalesChannelResponse>> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateSalesChannelRequest body
    ) {
        return ResponseEntity.ok(ApiResponse.success(salesChannelService.update(id, body)));
    }
}
