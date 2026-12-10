package com.pbread.module.report.service;

import com.pbread.module.report.dto.response.DashboardReportResponse;
import com.pbread.module.report.dto.response.ProfitAnalyticsResponse;
import com.pbread.module.report.dto.response.ReconciliationResultResponse;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.UUID;

public interface ReportService {

    DashboardReportResponse getDashboard(LocalDate fromDate, LocalDate toDate);

    ProfitAnalyticsResponse getProfitAnalytics(String granularity, LocalDate fromDate, LocalDate toDate);

    ReconciliationResultResponse reconcileChannelCsv(UUID channelId, MultipartFile file);
}
