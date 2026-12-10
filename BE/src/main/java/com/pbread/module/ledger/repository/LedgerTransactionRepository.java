package com.pbread.module.ledger.repository;

import com.pbread.common.constant.LedgerTxType;
import com.pbread.module.ledger.entity.LedgerTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface LedgerTransactionRepository
        extends JpaRepository<LedgerTransaction, UUID>, JpaSpecificationExecutor<LedgerTransaction> {

    @Override
    @EntityGraph(attributePaths = {"fund", "targetFund", "category"})
    Page<LedgerTransaction> findAll(Specification<LedgerTransaction> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"fund", "targetFund", "category"})
    Optional<LedgerTransaction> findWithDetailsById(UUID id);

    boolean existsByExternalRefId(String externalRefId);

    Optional<LedgerTransaction> findByOrderIdAndTxTypeAndDeletedFalse(UUID orderId, LedgerTxType txType);

    @Query("""
            SELECT COALESCE(SUM(l.amount), 0)
            FROM LedgerTransaction l
            WHERE l.deleted = false
              AND l.txType = :txType
              AND l.occurredAt >= :from
              AND l.occurredAt < :to
            """)
    BigDecimal sumAmountByTypeAndPeriod(
            @Param("txType") LedgerTxType txType,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    java.util.List<LedgerTransaction> findByDeletedFalseAndTxTypeInAndOccurredAtGreaterThanEqualAndOccurredAtLessThan(
            java.util.Collection<LedgerTxType> txTypes,
            Instant from,
            Instant to
    );
}
