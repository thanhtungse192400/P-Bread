package com.pbread.module.ledger.repository;

import com.pbread.module.ledger.entity.Fund;
import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FundRepository extends JpaRepository<Fund, UUID> {

    @Override
    @EntityGraph(attributePaths = "channel")
    List<Fund> findAll(Sort sort);

    Optional<Fund> findByCodeIgnoreCase(String code);

    Optional<Fund> findByChannelId(UUID channelId);

    List<Fund> findByChannelIdIn(Collection<UUID> channelIds);

    boolean existsByCodeIgnoreCase(String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT f FROM Fund f WHERE f.id = :id")
    Optional<Fund> findByIdForUpdate(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT f FROM Fund f WHERE UPPER(f.code) = UPPER(:code)")
    Optional<Fund> findByCodeForUpdate(@Param("code") String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT f FROM Fund f WHERE f.channel.id = :channelId")
    Optional<Fund> findByChannelIdForUpdate(@Param("channelId") UUID channelId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT f FROM Fund f WHERE f.id IN :ids ORDER BY f.id ASC")
    List<Fund> findAllByIdInOrderByIdAscForUpdate(@Param("ids") Collection<UUID> ids);
}
