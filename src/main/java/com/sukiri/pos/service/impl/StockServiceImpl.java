package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.StockMapper;
import com.sukiri.pos.dto.request.AdjustmentRequest;
import com.sukiri.pos.dto.request.DeliveryRequest;
import com.sukiri.pos.dto.request.WastageRequest;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.dto.response.StockMovementResponse;
import com.sukiri.pos.entity.Delivery;
import com.sukiri.pos.entity.Ingredient;
import com.sukiri.pos.entity.MovementType;
import com.sukiri.pos.entity.StockMovement;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.InsufficientStockException;
import com.sukiri.pos.exceptions.InsufficientStockException.Shortage;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.repo.DeliveryRepository;
import com.sukiri.pos.repo.IngredientRepository;
import com.sukiri.pos.repo.StockMovementRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.SettingsService;
import com.sukiri.pos.service.StockService;
import com.sukiri.pos.service.calculation.CostCalculator;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Every change locks the ingredient first, then looks for the request key, then checks stock. */
@Service
@Transactional
class StockServiceImpl implements StockService {

	private static final int QUANTITY_SCALE = 3;

	/** Largest values the columns hold */
	private static final BigDecimal MAX_QUANTITY = new BigDecimal("99999999999.999");

	private static final BigDecimal MAX_UNIT_COST = new BigDecimal("99999999.999999");

	private final IngredientRepository ingredients;

	private final DeliveryRepository deliveries;

	private final StockMovementRepository movements;

	private final UserRepository users;

	private final SettingsService settings;

	private final Clock clock;

	StockServiceImpl(IngredientRepository ingredients, DeliveryRepository deliveries, StockMovementRepository movements,
			UserRepository users, SettingsService settings, Clock clock) {
		this.ingredients = ingredients;
		this.deliveries = deliveries;
		this.movements = movements;
		this.users = users;
		this.settings = settings;
		this.clock = clock;
	}

	@Override
	public StockMovementResponse receive(Long ingredientId, DeliveryRequest request) {
		Ingredient ingredient = lock(ingredientId);
		Optional<StockMovement> earlier = findEarlier(request.requestKey(), ingredientId, MovementType.RECEIVED);
		if (earlier.isPresent()) {
			return StockMapper.toResponse(earlier.get());
		}
		BigDecimal quantity = scaled(request.quantity());
		// Only a VAT-registered business can claim VAT back (STK-11).
		boolean vatReclaimable = request.vatReclaimable() && settings.get().vatRegistered();
		BigDecimal cost = CostCalculator.deliveryCost(request.costBeforeVat(), request.vatPaid(), vatReclaimable);
		BigDecimal unitCost = CostCalculator.unitCost(cost, quantity);
		if (unitCost.compareTo(MAX_UNIT_COST) > 0) {
			throw new InvalidFieldException("costBeforeVat", "The cost is too high for this quantity.");
		}
		// The average lies between two valid costs, so it needs no check of its own.
		ingredient.setAvgUnitCost(CostCalculator.averageUnitCost(ingredient.getQuantity(), ingredient.getAvgUnitCost(),
				quantity, cost));
		changeQuantity(ingredient, quantity, "quantity");
		Delivery delivery = deliveries.save(new Delivery(ingredient, quantity,
				CostCalculator.roundMoney(request.costBeforeVat()), CostCalculator.roundMoney(request.vatPaid()),
				vatReclaimable, LocalDate.now(clock), currentUser(), clock.instant()));
		return record(ingredient, MovementType.RECEIVED, quantity, unitCost, delivery, null, request.requestKey());
	}

	@Override
	public StockMovementResponse recordWastage(Long ingredientId, WastageRequest request) {
		return change(ingredientId, MovementType.WASTAGE, request.quantity().negate(), "quantity", request.reason(),
				request.requestKey());
	}

	@Override
	public StockMovementResponse adjust(Long ingredientId, AdjustmentRequest request) {
		if (request.quantityChange().signum() == 0) {
			throw new InvalidFieldException("quantityChange", "Enter the amount to add or remove.");
		}
		return change(ingredientId, MovementType.ADJUSTMENT, request.quantityChange(), "quantityChange",
				request.reason(), request.requestKey());
	}

	@Override
	@Transactional(readOnly = true)
	public PageResponse<StockMovementResponse> movements(Long ingredientId, Pageable page) {
		if (!ingredients.existsById(ingredientId)) {
			throw new NotFoundException("Ingredient");
		}
		return PageResponse.of(movements.findByIngredientIdOrderByIdDesc(ingredientId, page), StockMapper::toResponse);
	}

	/** Changes the quantity but not the average cost. */
	private StockMovementResponse change(Long ingredientId, MovementType type, BigDecimal requestedChange, String field,
			String reason, UUID requestKey) {
		Ingredient ingredient = lock(ingredientId);
		Optional<StockMovement> earlier = findEarlier(requestKey, ingredientId, type);
		if (earlier.isPresent()) {
			return StockMapper.toResponse(earlier.get());
		}
		BigDecimal change = scaled(requestedChange);
		changeQuantity(ingredient, change, field);
		return record(ingredient, type, change, ingredient.getAvgUnitCost(), null, reason, requestKey);
	}

	private Ingredient lock(Long id) {
		return ingredients.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Ingredient"));
	}

	private Optional<StockMovement> findEarlier(UUID requestKey, Long ingredientId, MovementType type) {
		Optional<StockMovement> earlier = movements.findByRequestKey(requestKey);
		earlier.ifPresent(movement -> {
			if (movement.getType() != type || !movement.getIngredient().getId().equals(ingredientId)) {
				throw new InvalidFieldException("requestKey", "This key was already used for a different stock change.");
			}
		});
		return earlier;
	}

	private static void changeQuantity(Ingredient ingredient, BigDecimal change, String field) {
		BigDecimal after = ingredient.getQuantity().add(change);
		if (after.signum() < 0) {
			throw new InsufficientStockException(List.of(new Shortage(ingredient.getName(), ingredient.getUnit(),
					ingredient.getQuantity(), change.negate(), List.of())));
		}
		if (after.compareTo(MAX_QUANTITY) > 0) {
			throw new InvalidFieldException(field, "The quantity in stock would be too large.");
		}
		ingredient.setQuantity(after);
	}

	private StockMovementResponse record(Ingredient ingredient, MovementType type, BigDecimal change,
			BigDecimal unitCost, Delivery delivery, String reason, UUID requestKey) {
		return StockMapper.toResponse(movements.saveAndFlush(new StockMovement(ingredient, type, change, unitCost,
				delivery, reason, requestKey, currentUser(), clock.instant())));
	}

	private User currentUser() {
		return users.getReferenceById(CurrentUser.get().id());
	}

	private static BigDecimal scaled(BigDecimal quantity) {
		return quantity.setScale(QUANTITY_SCALE, RoundingMode.HALF_UP);
	}

}
