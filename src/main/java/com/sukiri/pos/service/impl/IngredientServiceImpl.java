package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.StockMapper;
import com.sukiri.pos.dto.request.IngredientCreateRequest;
import com.sukiri.pos.dto.request.IngredientUpdateRequest;
import com.sukiri.pos.dto.response.IngredientResponse;
import com.sukiri.pos.dto.response.LowStockResponse;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.entity.Ingredient;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.exceptions.StaleDataException;
import com.sukiri.pos.repo.IngredientRepository;
import com.sukiri.pos.repo.RecipeLineRepository;
import com.sukiri.pos.repo.StockMovementRepository;
import com.sukiri.pos.service.IngredientService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class IngredientServiceImpl implements IngredientService {

	private static final long NEW = 0;

	private static final int QUANTITY_SCALE = 3;

	private final IngredientRepository ingredients;

	private final StockMovementRepository movements;

	private final RecipeLineRepository recipeLines;

	IngredientServiceImpl(IngredientRepository ingredients, StockMovementRepository movements,
			RecipeLineRepository recipeLines) {
		this.ingredients = ingredients;
		this.movements = movements;
		this.recipeLines = recipeLines;
	}

	@Override
	@Transactional(readOnly = true)
	public PageResponse<IngredientResponse> search(String search, boolean includeInactive, Pageable page) {
		return PageResponse.of(ingredients.search(search.strip(), includeInactive, page), StockMapper::toResponse);
	}

	@Override
	@Transactional(readOnly = true)
	public IngredientResponse get(Long id) {
		return StockMapper
			.toResponse(ingredients.findById(id).orElseThrow(() -> new NotFoundException("Ingredient")));
	}

	@Override
	public IngredientResponse create(IngredientCreateRequest request) {
		checkName(request.name(), NEW);
		Ingredient ingredient = new Ingredient();
		ingredient.setName(request.name());
		ingredient.setUnit(request.unit());
		ingredient.setLowStockLevel(scaled(request.lowStockLevel()));
		return StockMapper.toResponse(ingredients.saveAndFlush(ingredient));
	}

	@Override
	public IngredientResponse update(Long id, IngredientUpdateRequest request) {
		// The lock keeps this from writing back an old quantity while stock is moving.
		Ingredient ingredient = ingredients.findByIdForUpdate(id)
			.orElseThrow(() -> new NotFoundException("Ingredient"));
		StaleDataException.check(ingredient, request.version());
		checkName(request.name(), id);
		if (request.unit() != ingredient.getUnit() && movements.existsByIngredientId(id)) {
			throw new ApiException(ErrorCode.UNIT_LOCKED,
					"The unit cannot change after stock has moved. Create a new ingredient instead.");
		}
		if (!request.active() && ingredient.isActive()) {
			checkNotInUse(id);
		}
		ingredient.setName(request.name());
		ingredient.setUnit(request.unit());
		ingredient.setLowStockLevel(scaled(request.lowStockLevel()));
		ingredient.setActive(request.active());
		return StockMapper.toResponse(ingredients.saveAndFlush(ingredient));
	}

	@Override
	@Transactional(readOnly = true)
	public List<LowStockResponse> lowStock() {
		return ingredients.findLowStock().stream().map(StockMapper::toLowStock).toList();
	}

	private void checkName(String name, long ownId) {
		if (ingredients.existsByNameAndIdNot(name, ownId)) {
			throw new ApiException(ErrorCode.DUPLICATE_NAME, "There is already an ingredient called " + name + ".");
		}
	}

	private void checkNotInUse(Long id) {
		List<String> items = recipeLines.findActiveItemNamesUsing(id);
		if (!items.isEmpty()) {
			throw new ApiException(ErrorCode.INGREDIENT_IN_USE,
					"Active items use this ingredient: " + String.join(", ", items) + ". Change their recipes first.",
					Map.of("items", items));
		}
	}

	private static BigDecimal scaled(BigDecimal quantity) {
		return quantity.setScale(QUANTITY_SCALE, RoundingMode.HALF_UP);
	}

}
