package com.pbread.module.catalog.service.impl;

import com.pbread.common.constant.CategoryType;
import com.pbread.module.catalog.dto.request.CreateCategoryRequest;
import com.pbread.module.catalog.dto.request.UpdateCategoryRequest;
import com.pbread.module.catalog.dto.response.CategoryResponse;
import com.pbread.module.catalog.entity.Category;
import com.pbread.module.catalog.mapper.CatalogMapper;
import com.pbread.module.catalog.repository.CategoryRepository;
import com.pbread.module.catalog.service.CategoryService;
import com.pbread.module.catalog.validation.CatalogValidation;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.ASC, "name");

    private final CategoryRepository categoryRepository;
    private final CatalogValidation catalogValidation;
    private final CatalogMapper catalogMapper;

    @Override
    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories(CategoryType type, Boolean activeOnly) {
        boolean onlyActive = Boolean.TRUE.equals(activeOnly);
        List<Category> categories;

        if (type != null && onlyActive) {
            categories = categoryRepository.findByTypeAndActiveTrue(type, DEFAULT_SORT);
        } else if (type != null) {
            categories = categoryRepository.findByType(type, DEFAULT_SORT);
        } else if (onlyActive) {
            categories = categoryRepository.findByActiveTrue(DEFAULT_SORT);
        } else {
            categories = categoryRepository.findAll(DEFAULT_SORT);
        }

        return categories.stream()
                .map(catalogMapper::toCategoryResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResponse getById(UUID id) {
        return catalogMapper.toCategoryResponse(catalogValidation.validateGetCategory(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CategoryResponse create(CreateCategoryRequest request) {
        catalogValidation.validateCreateCategory(request);

        Category entity = Category.builder()
                .name(request.getName().trim())
                .type(request.getType())
                .description(trimOrNull(request.getDescription()))
                .active(true)
                .build();

        return catalogMapper.toCategoryResponse(categoryRepository.save(entity));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CategoryResponse update(UUID id, UpdateCategoryRequest request) {
        Category existing = catalogValidation.validateUpdateCategory(id, request);
        existing.setName(request.getName().trim());
        existing.setType(request.getType());
        existing.setDescription(trimOrNull(request.getDescription()));
        existing.setActive(request.getActive());
        return catalogMapper.toCategoryResponse(categoryRepository.save(existing));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deactivate(UUID id) {
        Category existing = catalogValidation.validateGetCategory(id);
        existing.setActive(false);
        categoryRepository.save(existing);
    }

    private String trimOrNull(String input) {
        if (input == null) {
            return null;
        }
        String trimmed = input.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
