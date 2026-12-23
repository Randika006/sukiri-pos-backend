package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.CategoryCreateRequest;
import com.sukiri.pos.dto.request.CategoryUpdateRequest;
import com.sukiri.pos.dto.response.CategoryResponse;
import java.util.List;

public interface CategoryService {

	List<CategoryResponse> list(boolean includeInactive);

	CategoryResponse get(Long id);

	CategoryResponse create(CategoryCreateRequest request);

	CategoryResponse update(Long id, CategoryUpdateRequest request);

}
