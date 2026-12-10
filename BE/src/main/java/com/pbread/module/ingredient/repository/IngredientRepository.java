package com.pbread.module.ingredient.repository;

import com.pbread.module.ingredient.entity.Ingredient;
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

import java.util.Optional;
import java.util.UUID;

public interface IngredientRepository extends JpaRepository<Ingredient, UUID>, JpaSpecificationExecutor<Ingredient> {

    boolean existsByNameIgnoreCaseAndUnitIgnoreCase(String name, String unit);

    boolean existsByNameIgnoreCaseAndUnitIgnoreCaseAndIdNot(String name, String unit, UUID id);

    @Override
    @EntityGraph(attributePaths = "category")
    Page<Ingredient> findAll(Specification<Ingredient> spec, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Optional<Ingredient> findWithCategoryById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("SELECT i FROM Ingredient i JOIN FETCH i.category WHERE i.id = :id")
    Optional<Ingredient> findByIdForUpdate(@Param("id") UUID id);
}
