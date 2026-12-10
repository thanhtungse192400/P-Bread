package com.pbread.module.report.controller;

import com.pbread.common.response.ApiResponse;
import com.pbread.module.report.dto.response.DashboardReportResponse;
import com.pbread.module.report.dto.response.ProfitAnalyticsResponse;
import com.pbread.module.report.dto.response.ReconciliationResultResponse;
import com.pbread.module.report.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.UUID;

// P-Bread P&L dashboard (Asia/Ho_Chi_Minh) & Shopee/Grab CSV reconciliation adapter.
@RestController
@RequestMapping("/api/v1")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    @GetMapping("/reports/dashboard")
    public ResponseEntity<ApiResponse<DashboardReportResponse>> dashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(ApiResponse.success(reportService.getDashboard(from, to)));
    }

    @GetMapping("/reports/profit-analytics")
    public ResponseEntity<ApiResponse<ProfitAnalyticsResponse>> profitAnalytics(
            @RequestParam(defaultValue = "WEEK") String granularity,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return ResponseEntity.ok(ApiResponse.success(reportService.getProfitAnalytics(granularity, from, to)));
    }

    @PostMapping(value = "/reconciliation/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ReconciliationResultResponse>> reconcileCsv(
            @RequestParam UUID channelId,
            @RequestPart("file") MultipartFile file
    ) {
        return ResponseEntity.ok(ApiResponse.success(reportService.reconcileChannelCsv(channelId, file)));
    }
}
