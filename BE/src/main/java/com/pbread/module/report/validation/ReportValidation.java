package com.pbread.module.report.validation;

import com.pbread.module.channel.entity.SalesChannel;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.UUID;

public interface ReportValidation {

    void validateDateRange(LocalDate fromDate, LocalDate toDate);

    SalesChannel validateReconcileCsvUpload(UUID channelId, MultipartFile file);
}
