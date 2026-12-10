package com.pbread.module.channel.service.impl;

import com.pbread.common.constant.FundType;
import com.pbread.common.constant.PaymentType;
import com.pbread.module.channel.dto.request.CreateSalesChannelRequest;
import com.pbread.module.channel.dto.request.UpdateSalesChannelRequest;
import com.pbread.module.channel.dto.response.SalesChannelResponse;
import com.pbread.module.channel.entity.SalesChannel;
import com.pbread.module.channel.mapper.ChannelMapper;
import com.pbread.module.channel.repository.SalesChannelRepository;
import com.pbread.module.channel.service.SalesChannelService;
import com.pbread.module.channel.validation.ChannelValidation;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.repository.FundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SalesChannelServiceImpl implements SalesChannelService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.ASC, "name");
    private static final String DIRECT_CODE = "DIRECT";

    private final SalesChannelRepository salesChannelRepository;
    private final FundRepository fundRepository;
    private final ChannelValidation channelValidation;
    private final ChannelMapper channelMapper;

    @Override
    @Transactional(readOnly = true)
    public List<SalesChannelResponse> listChannels(Boolean activeOnly) {
        List<SalesChannel> channels = Boolean.TRUE.equals(activeOnly)
                ? salesChannelRepository.findByActiveTrue(DEFAULT_SORT)
                : salesChannelRepository.findAll(DEFAULT_SORT);

        if (channels.isEmpty()) {
            return List.of();
        }

        List<UUID> channelIds = channels.stream().map(SalesChannel::getId).toList();
        Map<UUID, Fund> walletsByChannel = fundRepository.findByChannelIdIn(channelIds).stream()
                .filter(f -> f.getChannel() != null)
                .collect(Collectors.toMap(f -> f.getChannel().getId(), Function.identity()));

        return channels.stream()
                .map(c -> channelMapper.toResponse(c, walletsByChannel.get(c.getId())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SalesChannelResponse getById(UUID id) {
        SalesChannel channel = channelValidation.validateGetChannel(id);
        Fund wallet = fundRepository.findByChannelId(id).orElse(null);
        return channelMapper.toResponse(channel, wallet);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesChannelResponse create(CreateSalesChannelRequest request) {
        String normalizedCode = channelValidation.validateCreateChannel(request);

        BigDecimal rate = scaleRate(request.getDefaultCommissionRate());
        SalesChannel channel = SalesChannel.builder()
                .code(normalizedCode)
                .name(request.getName().trim())
                .defaultCommissionRate(rate)
                .defaultPaymentType(request.getDefaultPaymentType())
                .requireExternalOrderCode(Boolean.TRUE.equals(request.getRequireExternalOrderCode()))
                .active(true)
                .build();

        SalesChannel savedChannel = salesChannelRepository.save(channel);

        boolean shouldCreateWallet = request.getCreateAppWallet() != null
                ? request.getCreateAppWallet()
                : (!DIRECT_CODE.equals(normalizedCode) && request.getDefaultPaymentType() == PaymentType.APP_PREPAID);

        Fund createdWallet = null;
        if (shouldCreateWallet) {
            String walletCode = normalizedCode + "_WALLET";
            if (!fundRepository.existsByCodeIgnoreCase(walletCode)) {
                Fund walletFund = Fund.builder()
                        .code(walletCode)
                        .name("Ví chờ đối soát " + savedChannel.getName())
                        .fundType(FundType.APP_WALLET)
                        .channel(savedChannel)
                        .balance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                        .active(true)
                        .build();
                createdWallet = fundRepository.save(walletFund);
            }
        }

        return channelMapper.toResponse(savedChannel, createdWallet);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SalesChannelResponse update(UUID id, UpdateSalesChannelRequest request) {
        SalesChannel existing = channelValidation.validateUpdateChannel(id, request);
        existing.setName(request.getName().trim());
        existing.setDefaultCommissionRate(scaleRate(request.getDefaultCommissionRate()));
        existing.setDefaultPaymentType(request.getDefaultPaymentType());
        existing.setRequireExternalOrderCode(request.getRequireExternalOrderCode());
        existing.setActive(request.getActive());

        SalesChannel saved = salesChannelRepository.save(existing);
        Fund wallet = fundRepository.findByChannelId(id).orElse(null);
        return channelMapper.toResponse(saved, wallet);
    }

    private BigDecimal scaleRate(BigDecimal rate) {
        return (rate == null ? BigDecimal.ZERO : rate).setScale(2, RoundingMode.HALF_UP);
    }
}
