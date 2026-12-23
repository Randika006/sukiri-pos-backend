package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.MenuMapper;
import com.sukiri.pos.dto.request.CategoryCreateRequest;
import com.sukiri.pos.dto.request.CategoryUpdateRequest;
import com.sukiri.pos.dto.response.CategoryResponse;
import com.sukiri.pos.entity.Category;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.exceptions.StaleDataException;
import com.sukiri.pos.repo.CategoryRepository;
import com.sukiri.pos.repo.ItemRepository;
import com.sukiri.pos.service.CategoryService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class CategoryServiceImpl implements CategoryService {

	private static final long NEW = 0;

	private final CategoryRepository categories;

	private final ItemRepository items;

	CategoryServiceImpl(CategoryRepository categories, ItemRepository items) {
		this.categories = categories;
		this.items = items;
	}

	@Override
	@Transactional(readOnly = true)
	public List<CategoryResponse> list(boolean includeInactive) {
		return categories.findAllInOrder(includeInactive).stream().map(MenuMapper::toResponse).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public CategoryResponse get(Long id) {
		return MenuMapper.toResponse(categories.findById(id).orElseThrow(() -> new NotFoundException("Category")));
	}

	@Override
	public CategoryResponse create(CategoryCreateRequest request) {
		checkName(request.name(), NEW);
		Category category = new Category();
		category.setName(request.name());
		category.setSortOrder(request.sortOrder());
		return MenuMapper.toResponse(categories.saveAndFlush(category));
	}

	@Override
	public CategoryResponse update(Long id, CategoryUpdateRequest request) {
		// Saving an item locks its category too, so no item can join while this one is being deactivated.
		Category category = categories.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Category"));
		StaleDataException.check(category, request.version());
		if (request.active()) {
			checkName(request.name(), id);
		}
		else if (items.existsByCategoryIdAndActiveTrue(id)) {
			throw new ApiException(ErrorCode.CATEGORY_IN_USE,
					"This category still has active items. Move or deactivate them first.");
		}
		category.setName(request.name());
		category.setSortOrder(request.sortOrder());
		category.setActive(request.active());
		return MenuMapper.toResponse(categories.saveAndFlush(category));
	}

	private void checkName(String name, long ownId) {
		if (categories.existsByNameAndActiveTrueAndIdNot(name, ownId)) {
			throw new ApiException(ErrorCode.DUPLICATE_NAME, "There is already a category called " + name + ".");
		}
	}

}
