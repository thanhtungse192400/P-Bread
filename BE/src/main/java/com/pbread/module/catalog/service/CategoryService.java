package com.pbread.module.catalog.service;

import com.pbread.common.constant.CategoryType;
import com.pbread.module.catalog.dto.request.CreateCategoryRequest;
import com.pbread.module.catalog.dto.request.UpdateCategoryRequest;
import com.pbread.module.catalog.dto.response.CategoryResponse;

import java.util.List;
import java.util.UUID;

public interface CategoryService {

    List<CategoryResponse> listCategories(CategoryType type, Boolean activeOnly);

    CategoryResponse getById(UUID id);

    CategoryResponse create(CreateCategoryRequest request);

    CategoryResponse update(UUID id, UpdateCategoryRequest request);

    void deactivate(UUID id);
}
