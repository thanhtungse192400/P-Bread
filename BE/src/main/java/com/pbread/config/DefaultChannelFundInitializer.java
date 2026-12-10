package com.pbread.config;

import com.pbread.common.constant.FundType;
import com.pbread.common.constant.PaymentType;
import com.pbread.module.channel.entity.SalesChannel;
import com.pbread.module.channel.repository.SalesChannelRepository;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.repository.FundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Component
@RequiredArgsConstructor
public class DefaultChannelFundInitializer implements ApplicationRunner {

    private final SalesChannelRepository salesChannelRepository;
    private final FundRepository fundRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void run(ApplicationArguments args) {
        ensureCoreFund("CASH", "Tiền mặt tại két", FundType.CASH);
        ensureCoreFund("BANK", "Ngân hàng OCB", FundType.BANK);

        ensureChannel("DIRECT", "Bán tại quầy", new BigDecimal("0.00"), PaymentType.CASH, false, false);
        ensureChannel("SHOPEEFOOD", "ShopeeFood", new BigDecimal("25.00"), PaymentType.APP_PREPAID, true, true);
        ensureChannel("GRABFOOD", "GrabFood", new BigDecimal("25.00"), PaymentType.APP_PREPAID, true, true);
    }

    private void ensureCoreFund(String code, String name, FundType fundType) {
        if (fundRepository.existsByCodeIgnoreCase(code)) {
            return;
        }
        fundRepository.save(Fund.builder()
                .code(code)
                .name(name)
                .fundType(fundType)
                .balance(new BigDecimal("0.00"))
                .active(true)
                .build());
    }

    private void ensureChannel(
            String code,
            String name,
            BigDecimal commissionRate,
            PaymentType paymentType,
            boolean requireExternalCode,
            boolean withAppWallet
    ) {
        SalesChannel channel = salesChannelRepository.findByCodeIgnoreCase(code)
                .orElseGet(() -> salesChannelRepository.save(SalesChannel.builder()
                        .code(code)
                        .name(name)
                        .defaultCommissionRate(commissionRate)
                        .defaultPaymentType(paymentType)
                        .requireExternalOrderCode(requireExternalCode)
                        .active(true)
                        .build()));

        if (withAppWallet) {
            String walletCode = code + "_WALLET";
            if (!fundRepository.existsByCodeIgnoreCase(walletCode)) {
                fundRepository.save(Fund.builder()
                        .code(walletCode)
                        .name("Ví chờ đối soát " + name)
                        .fundType(FundType.APP_WALLET)
                        .channel(channel)
                        .balance(new BigDecimal("0.00"))
                        .active(true)
                        .build());
            }
        }
    }
}
