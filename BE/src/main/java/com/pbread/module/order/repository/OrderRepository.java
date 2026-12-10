package com.pbread.module.order.repository;

import com.pbread.common.constant.OrderPaymentStatus;
import com.pbread.module.order.entity.Order;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID>, JpaSpecificationExecutor<Order> {

    @Override
    @EntityGraph(attributePaths = "channel")
    Page<Order> findAll(Specification<Order> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"channel", "items"})
    Optional<Order> findWithDetailsById(UUID id);

    boolean existsByChannelIdAndExternalOrderCodeIgnoreCaseAndPaymentStatusNot(
            UUID channelId,
            String externalOrderCode,
            OrderPaymentStatus excludedStatus
    );

    @EntityGraph(attributePaths = "channel")
    Optional<Order> findByChannelIdAndExternalOrderCodeIgnoreCaseAndPaymentStatusNot(
            UUID channelId,
            String externalOrderCode,
            OrderPaymentStatus excludedStatus
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT DISTINCT o FROM Order o JOIN FETCH o.channel LEFT JOIN FETCH o.items WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = "channel")
    List<Order> findByPaymentStatusInAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            List<OrderPaymentStatus> statuses,
            Instant from,
            Instant to
    );
}
