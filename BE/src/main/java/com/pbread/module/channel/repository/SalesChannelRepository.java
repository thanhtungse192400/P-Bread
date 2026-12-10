package com.pbread.module.channel.repository;

import com.pbread.module.channel.entity.SalesChannel;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SalesChannelRepository extends JpaRepository<SalesChannel, UUID> {

    boolean existsByCodeIgnoreCase(String code);

    Optional<SalesChannel> findByCodeIgnoreCase(String code);

    List<SalesChannel> findByActiveTrue(Sort sort);
}
