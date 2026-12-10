package com.pbread.module.order.repository;

import com.pbread.common.constant.PaymentAttemptStatus;
import com.pbread.common.constant.PaymentType;
import com.pbread.common.constant.ReconcileStatus;
import com.pbread.module.order.entity.PaymentAttempt;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, UUID> {

    @EntityGraph(attributePaths = "order")
    Optional<PaymentAttempt> findByIdempotencyKey(UUID idempotencyKey);

    @EntityGraph(attributePaths = "order")
    Optional<PaymentAttempt> findByPayosOrderCode(Long payosOrderCode);

    @EntityGraph(attributePaths = "order")
    Optional<PaymentAttempt> findByPaymentReferenceIgnoreCase(String paymentReference);

    @EntityGraph(attributePaths = "order")
    Optional<PaymentAttempt> findWithOrderById(UUID id);

    List<PaymentAttempt> findByOrderIdOrderByCreatedAtDesc(UUID orderId);

    Optional<PaymentAttempt> findFirstByOrderIdAndStatusIn(UUID orderId, Collection<PaymentAttemptStatus> statuses);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT pa FROM PaymentAttempt pa WHERE pa.id = :id")
    Optional<PaymentAttempt> findByIdForUpdate(@Param("id") UUID id);

    @Query("SELECT pa.id FROM PaymentAttempt pa WHERE pa.status = :status AND pa.expiresAt <= :now")
    List<UUID> findExpiredAttemptIds(@Param("status") PaymentAttemptStatus status, @Param("now") Instant now);

    long countByReconcileStatusIn(Collection<ReconcileStatus> statuses);

    @EntityGraph(attributePaths = "order")
    Optional<PaymentAttempt> findFirstByPaymentTypeAndStatusInOrderByCreatedAtDesc(
            PaymentType paymentType,
            Collection<PaymentAttemptStatus> statuses
    );
}
