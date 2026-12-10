package com.pbread.module.ledger.mapper;

import com.pbread.module.ledger.dto.response.FundResponse;
import com.pbread.module.ledger.dto.response.LedgerTransactionResponse;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.entity.LedgerTransaction;
import org.springframework.stereotype.Component;

@Component
public class LedgerMapper {

    public FundResponse toFundResponse(Fund fund) {
        return FundResponse.builder()
                .id(fund.getId())
                .code(fund.getCode())
                .name(fund.getName())
                .fundType(fund.getFundType())
                .channelId(fund.getChannel() != null ? fund.getChannel().getId() : null)
                .channelName(fund.getChannel() != null ? fund.getChannel().getName() : null)
                .balance(fund.getBalance())
                .active(fund.isActive())
                .updatedAt(fund.getUpdatedAt())
                .build();
    }

    public LedgerTransactionResponse toLedgerResponse(LedgerTransaction tx) {
        return LedgerTransactionResponse.builder()
                .id(tx.getId())
                .txCode(tx.getTxCode())
                .txType(tx.getTxType())
                .fundId(tx.getFund().getId())
                .fundCode(tx.getFund().getCode())
                .fundName(tx.getFund().getName())
                .targetFundId(tx.getTargetFund() != null ? tx.getTargetFund().getId() : null)
                .targetFundCode(tx.getTargetFund() != null ? tx.getTargetFund().getCode() : null)
                .orderId(tx.getOrderId())
                .paymentAttemptId(tx.getPaymentAttemptId())
                .categoryId(tx.getCategory() != null ? tx.getCategory().getId() : null)
                .categoryName(tx.getCategory() != null ? tx.getCategory().getName() : null)
                .amount(tx.getAmount())
                .balanceAfter(tx.getBalanceAfter())
                .externalRefId(tx.getExternalRefId())
                .description(tx.getDescription())
                .occurredAt(tx.getOccurredAt())
                .createdBy(tx.getCreatedBy())
                .deleted(tx.isDeleted())
                .createdAt(tx.getCreatedAt())
                .build();
    }
}
