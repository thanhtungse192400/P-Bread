package com.pbread.module.catalog.repository;

import com.pbread.module.catalog.entity.InventoryMovement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, UUID> {

    List<InventoryMovement> findTop20ByProductIdOrderByCreatedAtDesc(UUID productId);
}
