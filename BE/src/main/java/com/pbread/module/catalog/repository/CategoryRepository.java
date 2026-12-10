package com.pbread.module.catalog.repository;

import com.pbread.common.constant.CategoryType;
import com.pbread.module.catalog.entity.Category;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    boolean existsByNameIgnoreCaseAndType(String name, CategoryType type);

    boolean existsByNameIgnoreCaseAndTypeAndIdNot(String name, CategoryType type, UUID id);

    List<Category> findByType(CategoryType type, Sort sort);

    List<Category> findByActiveTrue(Sort sort);

    List<Category> findByTypeAndActiveTrue(CategoryType type, Sort sort);
}
