package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.MenuMapper;
import com.sukiri.pos.dto.request.RecipeRequest;
import com.sukiri.pos.dto.response.RecipeResponse;
import com.sukiri.pos.dto.response.SettingsResponse;
import com.sukiri.pos.entity.AuditAction;
import com.sukiri.pos.entity.Ingredient;
import com.sukiri.pos.entity.Item;
import com.sukiri.pos.entity.RecipeLine;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.exceptions.StaleDataException;
import com.sukiri.pos.repo.IngredientRepository;
import com.sukiri.pos.repo.ItemRepository;
import com.sukiri.pos.repo.RecipeLineRepository;
import com.sukiri.pos.service.AuditService;
import com.sukiri.pos.service.RecipeService;
import com.sukiri.pos.service.SettingsService;
import com.sukiri.pos.service.calculation.CostCalculator;
import com.sukiri.pos.service.calculation.IncludedCharges;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class RecipeServiceImpl implements RecipeService {

	private static final int QUANTITY_SCALE = 3;

	private final ItemRepository items;

	private final IngredientRepository ingredients;

	private final RecipeLineRepository recipeLines;

	private final SettingsService settings;

	private final AuditService audit;

	private final EntityManager entityManager;

	RecipeServiceImpl(ItemRepository items, IngredientRepository ingredients, RecipeLineRepository recipeLines,
			SettingsService settings, AuditService audit, EntityManager entityManager) {
		this.items = items;
		this.ingredients = ingredients;
		this.recipeLines = recipeLines;
		this.settings = settings;
		this.audit = audit;
		this.entityManager = entityManager;
	}

	@Override
	@Transactional(readOnly = true)
	public RecipeResponse get(Long itemId) {
		return toResponse(items.findById(itemId).orElseThrow(() -> new NotFoundException("Item")));
	}

	@Override
	public RecipeResponse replace(Long itemId, RecipeRequest request) {
		Item item = items.findByIdForUpdate(itemId).orElseThrow(() -> new NotFoundException("Item"));
		StaleDataException.check(item, request.version());
		Map<Long, BigDecimal> wanted = quantitiesByIngredient(request);
		// The lock stops an ingredient being deactivated while it is added here.
		List<Ingredient> found = ingredients.findAllByIdForUpdate(wanted.keySet());
		if (found.size() < wanted.size()) {
			throw new InvalidFieldException("lines", "The recipe uses an ingredient that does not exist.");
		}
		for (Ingredient ingredient : found) {
			if (!ingredient.isActive()) {
				throw new InvalidFieldException("lines", ingredient.getName() + " is not active.");
			}
		}

		RecipeResponse before = toResponse(item);
		for (RecipeLine line : recipeLines.findByItem(itemId)) {
			BigDecimal quantity = wanted.remove(line.getIngredient().getId());
			if (quantity == null) {
				recipeLines.delete(line);
			}
			else {
				line.setQuantity(quantity);
			}
		}
		for (Ingredient ingredient : found) {
			BigDecimal quantity = wanted.get(ingredient.getId());
			if (quantity != null) {
				recipeLines.save(new RecipeLine(item, ingredient, quantity));
			}
		}
		// The recipe is part of the item, so another admin's older copy of the item must become stale.
		entityManager.lock(item, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
		recipeLines.flush();
		RecipeResponse after = toResponse(item);
		audit.record(AuditAction.RECIPE_UPDATED, itemId, before, after);
		return after;
	}

	private static Map<Long, BigDecimal> quantitiesByIngredient(RecipeRequest request) {
		Map<Long, BigDecimal> quantities = new LinkedHashMap<>();
		for (RecipeRequest.Line line : request.lines()) {
			BigDecimal quantity = line.quantity().setScale(QUANTITY_SCALE, RoundingMode.HALF_UP);
			if (quantities.put(line.ingredientId(), quantity) != null) {
				throw new InvalidFieldException("lines", "Each ingredient can be listed only once.");
			}
		}
		return quantities;
	}

	private RecipeResponse toResponse(Item item) {
		List<RecipeLine> lines = recipeLines.findByItem(item.getId());
		BigDecimal revenue = revenue(item.getPrice());
		BigDecimal cost = null;
		BigDecimal profit = null;
		BigDecimal margin = null;
		if (!lines.isEmpty()) {
			cost = CostCalculator.roundMoney(lines.stream()
				.map(line -> line.getQuantity().multiply(line.getIngredient().getAvgUnitCost()))
				.reduce(BigDecimal.ZERO, BigDecimal::add));
			profit = revenue.subtract(cost);
			margin = CostCalculator.marginPercent(revenue, cost);
		}
		return new RecipeResponse(item.getId(), item.getName(), item.getVersion(), item.getPrice(), revenue,
				lines.stream().map(MenuMapper::toResponse).toList(), cost, profit, margin);
	}

	/** An estimate for a dine-in sale, because the order type decides whether there is a service charge. */
	private BigDecimal revenue(BigDecimal price) {
		SettingsResponse current = settings.get();
		return IncludedCharges.remove(price,
				current.pricesIncludeServiceCharge() && current.serviceChargeOnDineIn() ? current.serviceChargeRate()
						: BigDecimal.ZERO,
				current.pricesIncludeVat() && current.vatRegistered() ? current.vatRate() : BigDecimal.ZERO);
	}

}
