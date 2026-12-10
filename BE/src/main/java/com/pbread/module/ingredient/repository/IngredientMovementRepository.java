package com.pbread.module.ingredient.repository;

import com.pbread.module.ingredient.entity.IngredientMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface IngredientMovementRepository extends JpaRepository<IngredientMovement, UUID> {

    Page<IngredientMovement> findByIngredientId(UUID ingredientId, Pageable pageable);
}
