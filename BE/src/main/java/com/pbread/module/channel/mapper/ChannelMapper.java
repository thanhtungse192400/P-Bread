package com.pbread.module.channel.mapper;

import com.pbread.module.channel.dto.response.SalesChannelResponse;
import com.pbread.module.channel.entity.SalesChannel;
import com.pbread.module.ledger.entity.Fund;
import org.springframework.stereotype.Component;

@Component
public class ChannelMapper {

    public SalesChannelResponse toResponse(SalesChannel channel, Fund linkedWallet) {
        return SalesChannelResponse.builder()
                .id(channel.getId())
                .code(channel.getCode())
                .name(channel.getName())
                .defaultCommissionRate(channel.getDefaultCommissionRate())
                .defaultPaymentType(channel.getDefaultPaymentType())
                .requireExternalOrderCode(channel.isRequireExternalOrderCode())
                .active(channel.isActive())
                .walletFundId(linkedWallet != null ? linkedWallet.getId() : null)
                .walletFundCode(linkedWallet != null ? linkedWallet.getCode() : null)
                .createdAt(channel.getCreatedAt())
                .updatedAt(channel.getUpdatedAt())
                .build();
    }
}
