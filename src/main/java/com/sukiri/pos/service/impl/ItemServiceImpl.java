package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.MenuMapper;
import com.sukiri.pos.dto.request.ItemCreateRequest;
import com.sukiri.pos.dto.request.ItemUpdateRequest;
import com.sukiri.pos.dto.response.ItemResponse;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.entity.AuditAction;
import com.sukiri.pos.entity.Category;
import com.sukiri.pos.entity.Item;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.exceptions.StaleDataException;
import com.sukiri.pos.repo.CategoryRepository;
import com.sukiri.pos.repo.ItemRepository;
import com.sukiri.pos.repo.RecipeLineRepository;
import com.sukiri.pos.service.AuditService;
import com.sukiri.pos.service.ItemService;
import com.sukiri.pos.service.calculation.CostCalculator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class ItemServiceImpl implements ItemService {

	private static final long NEW = 0;

	private final ItemRepository items;

	private final CategoryRepository categories;

	private final RecipeLineRepository recipeLines;

	private final AuditService audit;

	ItemServiceImpl(ItemRepository items, CategoryRepository categories, RecipeLineRepository recipeLines,
			AuditService audit) {
		this.items = items;
		this.categories = categories;
		this.recipeLines = recipeLines;
		this.audit = audit;
	}

	@Override
	@Transactional(readOnly = true)
	public PageResponse<ItemResponse> search(String search, Long categoryId, boolean includeInactive, Pageable page) {
		Page<Item> found = items.search(search.strip(), categoryId, includeInactive, page);
		List<Long> ids = found.map(Item::getId).getContent();
		Set<Long> withRecipe = recipeLines.findItemIdsWithRecipe(ids);
		Set<Long> outOfStock = recipeLines.findItemIdsOutOfStock(ids);
		return PageResponse.of(found, item -> MenuMapper.toResponse(item, withRecipe.contains(item.getId()),
				!outOfStock.contains(item.getId())));
	}

	@Override
	@Transactional(readOnly = true)
	public ItemResponse get(Long id) {
		return toResponse(items.findById(id).orElseThrow(() -> new NotFoundException("Item")));
	}

	@Override
	public ItemResponse create(ItemCreateRequest request) {
		Item item = new Item();
		apply(item, NEW, request.name(), request.categoryId(), request.price(), request.description(), true);
		ItemResponse created = toResponse(items.saveAndFlush(item));
		audit.record(AuditAction.ITEM_CREATED, created.id(), null, created);
		return created;
	}

	@Override
	public ItemResponse update(Long id, ItemUpdateRequest request) {
		Item item = items.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Item"));
		StaleDataException.check(item, request.version());
		if (request.active() && !item.isActive()) {
			Category category = item.getCategory();
			if (!category.isActive() && category.getId().equals(request.categoryId())) {
				throw new InvalidFieldException("active",
						"Its category was removed too. Restore the category " + category.getName() + " first.");
			}
			checkRecipeCanBeUsed(id);
		}
		ItemResponse before = toResponse(item);
		apply(item, id, request.name(), request.categoryId(), request.price(), request.description(),
				request.active());
		item.setAvailable(request.available());
		ItemResponse after = toResponse(items.saveAndFlush(item));
		audit.record(AuditAction.ITEM_UPDATED, id, before, after);
		return after;
	}

	@Override
	public ItemResponse setAvailable(Long id, boolean available) {
		Item item = items.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Item"));
		item.setAvailable(available);
		return toResponse(items.saveAndFlush(item));
	}

	private void apply(Item item, long ownId, String name, Long categoryId, BigDecimal price, String description,
			boolean active) {
		Category category = categories.findByIdForUpdate(categoryId)
			.orElseThrow(() -> new InvalidFieldException("categoryId", "This category does not exist."));
		if (active) {
			if (!category.isActive()) {
				throw new InvalidFieldException("categoryId", "This category is not active. Choose another one.");
			}
			if (items.existsByNameAndActiveTrueAndIdNot(name, ownId)) {
				throw new ApiException(ErrorCode.DUPLICATE_NAME, "There is already an item called " + name + ".");
			}
		}
		item.setName(name);
		item.setCategory(category);
		item.setPrice(CostCalculator.roundMoney(price));
		item.setDescription(description);
		item.setActive(active);
	}

	private void checkRecipeCanBeUsed(Long id) {
		List<String> inactive = recipeLines.findByItem(id)
			.stream()
			.filter(line -> !line.getIngredient().isActive())
			.map(line -> line.getIngredient().getName())
			.toList();
		if (!inactive.isEmpty()) {
			throw new InvalidFieldException("active",
					"The recipe uses inactive ingredients: " + String.join(", ", inactive) + ".");
		}
	}

	private ItemResponse toResponse(Item item) {
		List<Long> id = List.of(item.getId());
		return MenuMapper.toResponse(item, !recipeLines.findItemIdsWithRecipe(id).isEmpty(),
				recipeLines.findItemIdsOutOfStock(id).isEmpty());
	}

}
