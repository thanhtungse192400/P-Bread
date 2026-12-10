package com.pbread.module.channel.validation.impl;

import com.pbread.exception.BusinessValidationException;
import com.pbread.exception.DuplicateResourceException;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.channel.dto.request.CreateSalesChannelRequest;
import com.pbread.module.channel.dto.request.UpdateSalesChannelRequest;
import com.pbread.module.channel.entity.SalesChannel;
import com.pbread.module.channel.repository.SalesChannelRepository;
import com.pbread.module.channel.validation.ChannelValidation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class ChannelValidationImpl implements ChannelValidation {

    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private final SalesChannelRepository salesChannelRepository;

    @Override
    public String validateCreateChannel(CreateSalesChannelRequest request) {
        String normalizedCode = request.getCode().trim().toUpperCase(Locale.ROOT);
        if (salesChannelRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new DuplicateResourceException("Sales channel code already exists: " + normalizedCode);
        }
        ensureValidCommissionRate(request.getDefaultCommissionRate());
        return normalizedCode;
    }

    @Override
    public SalesChannel validateUpdateChannel(UUID channelId, UpdateSalesChannelRequest request) {
        SalesChannel existing = validateGetChannel(channelId);
        ensureValidCommissionRate(request.getDefaultCommissionRate());
        return existing;
    }

    @Override
    public SalesChannel validateGetChannel(UUID channelId) {
        return salesChannelRepository.findById(channelId)
                .orElseThrow(() -> new ResourceNotFoundException("Sales channel not found: " + channelId));
    }

    private void ensureValidCommissionRate(BigDecimal rate) {
        if (rate == null) {
            return;
        }
        if (rate.compareTo(BigDecimal.ZERO) < 0 || rate.compareTo(HUNDRED) > 0) {
            throw new BusinessValidationException("Commission rate must be between 0 and 100");
        }
    }
}
