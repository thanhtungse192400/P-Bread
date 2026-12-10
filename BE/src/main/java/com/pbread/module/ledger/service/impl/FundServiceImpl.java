package com.pbread.module.ledger.service.impl;

import com.pbread.common.constant.LedgerTxType;
import com.pbread.common.util.ReferenceCodeGenerator;
import com.pbread.config.SecurityContextHelper;
import com.pbread.exception.ResourceNotFoundException;
import com.pbread.module.ledger.dto.request.SettleAppWalletRequest;
import com.pbread.module.ledger.dto.response.FundResponse;
import com.pbread.module.ledger.dto.response.LedgerTransactionResponse;
import com.pbread.module.ledger.entity.Fund;
import com.pbread.module.ledger.entity.LedgerTransaction;
import com.pbread.module.ledger.mapper.LedgerMapper;
import com.pbread.module.ledger.repository.FundRepository;
import com.pbread.module.ledger.repository.LedgerTransactionRepository;
import com.pbread.module.ledger.service.FundService;
import com.pbread.module.ledger.validation.LedgerValidation;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FundServiceImpl implements FundService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.ASC, "code");

    private final FundRepository fundRepository;
    private final LedgerTransactionRepository ledgerRepository;
    private final LedgerValidation ledgerValidation;
    private final LedgerMapper ledgerMapper;

    @Override
    @Transactional(readOnly = true)
    public List<FundResponse> listFunds() {
        return fundRepository.findAll(DEFAULT_SORT).stream()
                .map(ledgerMapper::toFundResponse)
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LedgerTransactionResponse settleAppWalletToBank(SettleAppWalletRequest request) {
        UUID targetId = request.getTargetBankFundId() != null
                ? request.getTargetBankFundId()
                : fundRepository.findByCodeIgnoreCase("BANK")
                        .orElseThrow(() -> new ResourceNotFoundException("Default BANK fund not found"))
                        .getId();

        // Deterministic lock order (ORDER BY id ASC) prevents deadlock between concurrent settlements.
        Map<UUID, Fund> lockedFunds = fundRepository
                .findAllByIdInOrderByIdAscForUpdate(Set.of(request.getSourceFundId(), targetId))
                .stream()
                .collect(Collectors.toMap(Fund::getId, Function.identity()));

        Fund source = lockedFunds.get(request.getSourceFundId());
        if (source == null) {
            throw new ResourceNotFoundException("Source fund not found: " + request.getSourceFundId());
        }
        Fund target = lockedFunds.get(targetId);
        if (target == null) {
            throw new ResourceNotFoundException("Target bank fund not found: " + targetId);
        }

        ledgerValidation.validateSettlement(source, target, request);

        BigDecimal amount = request.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal sourceBalanceAfter = source.getBalance().subtract(amount).setScale(2, RoundingMode.HALF_UP);
        BigDecimal targetBalanceAfter = target.getBalance().add(amount).setScale(2, RoundingMode.HALF_UP);

        source.setBalance(sourceBalanceAfter);
        target.setBalance(targetBalanceAfter);
        fundRepository.save(source);
        fundRepository.save(target);

        String desc = (request.getDescription() != null && !request.getDescription().trim().isEmpty())
                ? request.getDescription().trim()
                : "Tất toán ví " + source.getCode() + " về " + target.getCode();
        String extRef = (request.getExternalRefId() != null && !request.getExternalRefId().trim().isEmpty())
                ? request.getExternalRefId().trim()
                : null;

        LedgerTransaction settlementTx = LedgerTransaction.builder()
                .txCode(ReferenceCodeGenerator.generate("ST"))
                .txType(LedgerTxType.TRANSFER_SETTLEMENT)
                .fund(source)
                .targetFund(target)
                .amount(amount)
                .balanceAfter(targetBalanceAfter)
                .externalRefId(extRef)
                .description(desc)
                .occurredAt(Instant.now())
                .createdBy(SecurityContextHelper.getCurrentUserId())
                .deleted(false)
                .build();

        return ledgerMapper.toLedgerResponse(ledgerRepository.save(settlementTx));
    }
}
