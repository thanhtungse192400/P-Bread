package com.pbread.module.report.validation.impl;

import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.channel.entity.SalesChannel;
import com.pbread.module.channel.repository.SalesChannelRepository;
import com.pbread.module.report.validation.ReportValidation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ReportValidationImpl implements ReportValidation {

    private final SalesChannelRepository salesChannelRepository;

    @Override
    public void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate.isAfter(toDate)) {
            throw new BusinessValidationException("fromDate must not be after toDate");
        }
    }

    @Override
    public SalesChannel validateReconcileCsvUpload(UUID channelId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessValidationException("CSV reconciliation file must not be empty");
        }
        return salesChannelRepository.findById(channelId)
                .orElseThrow(() -> new ResourceNotFoundException("Sales channel not found: " + channelId));
    }
}
