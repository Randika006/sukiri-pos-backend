package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.KotMapper;
import com.sukiri.pos.dto.mapper.OrderMapper;
import com.sukiri.pos.dto.request.KotSendRequest;
import com.sukiri.pos.dto.request.LineCancelRequest;
import com.sukiri.pos.dto.request.OrderCancelRequest;
import com.sukiri.pos.dto.response.KotResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.dto.response.PrintJobResponse;
import com.sukiri.pos.entity.Approval;
import com.sukiri.pos.entity.ApprovalAction;
import com.sukiri.pos.entity.AuditAction;
import com.sukiri.pos.entity.Ingredient;
import com.sukiri.pos.entity.Kot;
import com.sukiri.pos.entity.KotType;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderLine;
import com.sukiri.pos.entity.OrderLineStatus;
import com.sukiri.pos.entity.OrderStatus;
import com.sukiri.pos.entity.OrderType;
import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.StockMovement;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.InsufficientStockException;
import com.sukiri.pos.exceptions.InsufficientStockException.Shortage;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.repo.IngredientRepository;
import com.sukiri.pos.repo.KotRepository;
import com.sukiri.pos.repo.OrderRepository;
import com.sukiri.pos.repo.PrintJobRepository;
import com.sukiri.pos.repo.RecipeLineRepository;
import com.sukiri.pos.repo.RecipeQuantity;
import com.sukiri.pos.repo.StockMovementRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.ApprovalService;
import com.sukiri.pos.service.ApprovalService.Approver;
import com.sukiri.pos.service.AuditService;
import com.sukiri.pos.service.KotService;
import com.sukiri.pos.service.calculation.CostCalculator;
import com.sukiri.pos.service.printing.KotLayout;
import com.sukiri.pos.service.printing.PrintJobQueued;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Locks the order first, then ingredients in id order, which prevents most deadlocks. */
@Service
@Transactional
class KotServiceImpl implements KotService {

	private final OrderRepository orders;

	private final LockedOrders locked;

	private final OrderPricing pricing;

	private final RecipeLineRepository recipeLines;

	private final IngredientRepository ingredients;

	private final StockMovementRepository movements;

	private final KotRepository kots;

	private final PrintJobRepository printJobs;

	private final KotLayout layout;

	private final UserRepository users;

	private final ApprovalService approvals;

	private final AuditService audit;

	private final ApplicationEventPublisher events;

	private final Clock clock;

	KotServiceImpl(OrderRepository orders, LockedOrders locked, OrderPricing pricing, RecipeLineRepository recipeLines,
			IngredientRepository ingredients, StockMovementRepository movements, KotRepository kots,
			PrintJobRepository printJobs, KotLayout layout, UserRepository users, ApprovalService approvals,
			AuditService audit, ApplicationEventPublisher events, Clock clock) {
		this.orders = orders;
		this.locked = locked;
		this.pricing = pricing;
		this.recipeLines = recipeLines;
		this.ingredients = ingredients;
		this.movements = movements;
		this.kots = kots;
		this.printJobs = printJobs;
		this.layout = layout;
		this.users = users;
		this.approvals = approvals;
		this.audit = audit;
		this.events = events;
		this.clock = clock;
	}

	@Override
	public OrderResponse send(Long orderId, KotSendRequest request) {
		Order order = locked.any(orderId);
		Optional<Kot> earlier = kots.findByRequestKey(request.requestKey());
		if (earlier.isPresent()) {
			if (!earlier.get().getOrder().getId().equals(orderId)) {
				throw new InvalidFieldException("requestKey", "This key was already used for a different order.");
			}
			return OrderMapper.toResponse(order);
		}
		LockedOrders.checkOpen(order);
		List<OrderLine> lines = order.linesWith(OrderLineStatus.PENDING);
		if (lines.isEmpty()) {
			throw new ApiException(ErrorCode.NOTHING_TO_SEND, "Everything on this order was already sent to the kitchen.");
		}
		if (order.getOrderType() == OrderType.DINE_IN && order.getTableRef() == null) {
			throw new InvalidFieldException("tableRef", "Enter the table before sending the order to the kitchen.");
		}

		Map<Long, List<RecipeQuantity>> recipes = recipeLines
			.findQuantities(lines.stream().map(line -> line.getItem().getId()).distinct().toList())
			.stream()
			.collect(Collectors.groupingBy(RecipeQuantity::itemId));
		lines.forEach(line -> SellableItems.check(line.getItem(), recipes.containsKey(line.getItem().getId())));

		Map<Long, BigDecimal> needed = new TreeMap<>();
		for (OrderLine line : lines) {
			recipes.get(line.getItem().getId())
				.forEach(part -> needed.merge(part.ingredientId(), usedBy(line, part), BigDecimal::add));
		}
		Map<Long, Ingredient> stock = ingredients.findAllByIdForUpdate(needed.keySet())
			.stream()
			.collect(Collectors.toMap(Ingredient::getId, Function.identity()));
		checkStock(needed, stock, lines, recipes);

		Instant now = clock.instant();
		KotType type = kots.existsByOrderIdAndType(orderId, KotType.NEW) ? KotType.ADDITIONAL : KotType.NEW;
		for (OrderLine line : lines) {
			BigDecimal cost = recipes.get(line.getItem().getId())
				.stream()
				.map(part -> usedBy(line, part).multiply(stock.get(part.ingredientId()).getAvgUnitCost()))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
			line.send(CostCalculator.roundMoney(cost), now);
		}
		order.markSent();
		order.updateFoodCost();
		Kot kot = issue(order, type, request.requestKey(), lines, now);
		String description = "Order %06d, ticket %04d".formatted(orderId, kot.getId());
		needed.forEach((ingredientId, used) -> {
			Ingredient ingredient = stock.get(ingredientId);
			ingredient.setQuantity(ingredient.getQuantity().subtract(used));
			movements.save(StockMovement.usedBy(kot, ingredient, used, description));
		});
		return save(order);
	}

	private static BigDecimal usedBy(OrderLine line, RecipeQuantity part) {
		return part.quantity().multiply(BigDecimal.valueOf(line.getQuantity()));
	}

	/** Lists every shortage at once, with the items that need it. */
	private static void checkStock(Map<Long, BigDecimal> needed, Map<Long, Ingredient> stock, List<OrderLine> lines,
			Map<Long, List<RecipeQuantity>> recipes) {
		List<Shortage> shortages = new ArrayList<>();
		needed.forEach((ingredientId, quantity) -> {
			Ingredient ingredient = stock.get(ingredientId);
			if (ingredient.getQuantity().compareTo(quantity) < 0) {
				List<String> items = lines.stream()
					.filter(line -> recipes.get(line.getItem().getId())
						.stream()
						.anyMatch(part -> part.ingredientId().equals(ingredientId)))
					.map(OrderLine::getItemName)
					.distinct()
					.toList();
				shortages.add(new Shortage(ingredient.getName(), ingredient.getUnit(), ingredient.getQuantity(),
						quantity, items));
			}
		});
		if (!shortages.isEmpty()) {
			throw new InsufficientStockException(shortages);
		}
	}

	@Override
	public OrderResponse cancelLine(Long orderId, Long lineId, LineCancelRequest request, String device) {
		Approver approver = pricing.checkApproval(request.approval(), device);
		Order order = locked.open(orderId);
		OrderLine line = LockedOrders.line(order, lineId);
		if (line.getStatus() == OrderLineStatus.CANCELLED) {
			return OrderMapper.toResponse(order);
		}
		if (line.getStatus() == OrderLineStatus.PENDING) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS,
					line.getItemName() + " was not sent to the kitchen yet, so it can simply be removed.");
		}
		Approval approval = approve(ApprovalAction.CANCEL_LINE, order, approver, request.reason());
		Instant now = clock.instant();
		line.cancel(request.reason(), approval, now, LocalDate.now(clock));
		order.updateFoodCost();
		pricing.recalculate(order, approver);
		issue(order, KotType.CANCELLED, null, List.of(line), now);
		audit.record(AuditAction.LINE_CANCELLED, orderId, null, new CancelledLine(lineId, line.getItemName(),
				line.getQuantity(), line.getLineTotal(), line.getFoodCost(), request.reason()));
		return save(order);
	}

	/** What the audit log keeps for a cancelled line */
	private record CancelledLine(Long lineId, String itemName, int quantity, BigDecimal lineTotal, BigDecimal foodCost,
			String reason) {
	}

	/** The totals are kept, so that it stays clear what was cancelled. */
	@Override
	public OrderResponse cancelOrder(Long orderId, OrderCancelRequest request, String device) {
		Approver approver = pricing.checkApproval(request.approval(), device);
		Order order = locked.any(orderId);
		if (order.getStatus() == OrderStatus.CANCELLED) {
			return OrderMapper.toResponse(order);
		}
		LockedOrders.checkOpen(order);
		Instant now = clock.instant();
		if (order.getStatus() == OrderStatus.SENT) {
			if (request.reason() == null) {
				throw new InvalidFieldException("reason", "Give a reason for cancelling an order the kitchen has.");
			}
			Approval approval = approve(ApprovalAction.CANCEL_ORDER, order, approver, request.reason());
			List<OrderLine> sent = order.linesWith(OrderLineStatus.SENT);
			sent.forEach(line -> line.cancel(request.reason(), approval, now, LocalDate.now(clock)));
			order.updateFoodCost();
			if (!sent.isEmpty()) {
				issue(order, KotType.CANCELLED, null, sent, now);
			}
		}
		order.cancel(request.reason(), currentUser(), now);
		OrderResponse saved = save(order);
		audit.record(AuditAction.ORDER_CANCELLED, orderId, null, saved);
		return saved;
	}

	private Approval approve(ApprovalAction action, Order order, Approver approver, String reason) {
		if (approver == null) {
			throw new ApiException(ErrorCode.APPROVAL_REQUIRED,
					"The kitchen already has this, so an admin must approve cancelling it.");
		}
		return approvals.record(action, order, approver, reason);
	}

	@Override
	@Transactional(readOnly = true)
	public List<KotResponse> ofOrder(Long orderId) {
		if (!orders.existsById(orderId)) {
			throw new NotFoundException("Order");
		}
		return kots.findByOrderIdOrderById(orderId)
			.stream()
			.map(kot -> KotMapper.toResponse(kot, printJobs.findFirstByKotIdOrderByIdDesc(kot.getId())))
			.toList();
	}

	@Override
	public PrintJobResponse reprint(Long kotId) {
		Kot kot = kots.findById(kotId).orElseThrow(() -> new NotFoundException("Kitchen ticket"));
		return KotMapper.toResponse(print(kot, true, clock.instant()));
	}

	@Override
	@Transactional(readOnly = true)
	public PrintJobResponse printJob(Long id) {
		return KotMapper.toResponse(printJobs.findById(id).orElseThrow(() -> new NotFoundException("Print")));
	}

	private Kot issue(Order order, KotType type, UUID requestKey, List<OrderLine> lines, Instant at) {
		Kot kot = kots.save(new Kot(order, type, requestKey, lines, currentUser(), at));
		print(kot, false, at);
		return kot;
	}

	/** Saved with the ticket, and sent to the printer only once both are committed. */
	private PrintJob print(Kot kot, boolean reprint, Instant at) {
		PrintJob job = printJobs.save(new PrintJob(kot, reprint ? KotLayout.REPRINT : null, layout.render(kot, reprint),
				currentUser(), at));
		events.publishEvent(new PrintJobQueued(job.getPrinter()));
		return job;
	}

	private OrderResponse save(Order order) {
		return OrderMapper.toResponse(orders.saveAndFlush(order));
	}

	private User currentUser() {
		return users.getReferenceById(CurrentUser.get().id());
	}

}
