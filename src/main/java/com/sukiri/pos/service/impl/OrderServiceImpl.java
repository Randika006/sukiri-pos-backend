package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.OrderMapper;
import com.sukiri.pos.dto.request.ApprovalRequest;
import com.sukiri.pos.dto.request.DiscountRequest;
import com.sukiri.pos.dto.request.OrderCancelRequest;
import com.sukiri.pos.dto.request.OrderCreateRequest;
import com.sukiri.pos.dto.request.OrderDetailsRequest;
import com.sukiri.pos.dto.request.OrderLineAddRequest;
import com.sukiri.pos.dto.request.OrderLineRemoveRequest;
import com.sukiri.pos.dto.request.OrderLineUpdateRequest;
import com.sukiri.pos.dto.request.OrderSearch;
import com.sukiri.pos.dto.response.CustomerOrdersResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.dto.response.OrderSummaryResponse;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.dto.response.SettingsResponse;
import com.sukiri.pos.entity.Approval;
import com.sukiri.pos.entity.ApprovalAction;
import com.sukiri.pos.entity.AuditAction;
import com.sukiri.pos.entity.Customer;
import com.sukiri.pos.entity.Discount;
import com.sukiri.pos.entity.DiscountType;
import com.sukiri.pos.entity.Item;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderLine;
import com.sukiri.pos.entity.OrderLineStatus;
import com.sukiri.pos.entity.OrderStatus;
import com.sukiri.pos.entity.OrderType;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.repo.CustomerRepository;
import com.sukiri.pos.repo.ItemRepository;
import com.sukiri.pos.repo.OrderRepository;
import com.sukiri.pos.repo.RecipeLineRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.ApprovalService;
import com.sukiri.pos.service.ApprovalService.Approver;
import com.sukiri.pos.service.AuditService;
import com.sukiri.pos.service.OrderService;
import com.sukiri.pos.service.SettingsService;
import com.sukiri.pos.service.calculation.OrderCalculator;
import com.sukiri.pos.service.calculation.OrderCalculator.Rates;
import com.sukiri.pos.service.calculation.OrderCalculator.Result;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Every change checks the approval password first, because that is slow, and then locks the order. */
@Service
@Transactional
class OrderServiceImpl implements OrderService {

	private static final int MAX_LINES = 100;

	/** The largest amount the columns hold */
	private static final BigDecimal MAX_MONEY = new BigDecimal("9999999999.99");

	private static final BigDecimal HUNDRED = new BigDecimal("100");

	private final OrderRepository orders;

	private final ItemRepository items;

	private final RecipeLineRepository recipeLines;

	private final CustomerRepository customers;

	private final UserRepository users;

	private final SettingsService settings;

	private final ApprovalService approvals;

	private final AuditService audit;

	private final Clock clock;

	OrderServiceImpl(OrderRepository orders, ItemRepository items, RecipeLineRepository recipeLines,
			CustomerRepository customers, UserRepository users, SettingsService settings, ApprovalService approvals,
			AuditService audit, Clock clock) {
		this.orders = orders;
		this.items = items;
		this.recipeLines = recipeLines;
		this.customers = customers;
		this.users = users;
		this.settings = settings;
		this.approvals = approvals;
		this.audit = audit;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public PageResponse<OrderSummaryResponse> search(OrderSearch search, Pageable page) {
		Instant from = search.date() == null ? null : startOf(search.date());
		Instant before = search.date() == null ? null : startOf(search.date().plusDays(1));
		Instant today = startOf(LocalDate.now(clock));
		return PageResponse.of(orders.search(search.number(), search.status(), search.open(), from, before,
				search.customerId(), page), order -> OrderMapper.toSummary(order, today));
	}

	@Override
	@Transactional(readOnly = true)
	public CustomerOrdersResponse ordersOfCustomer(Long customerId, Pageable page) {
		if (!customers.existsById(customerId)) {
			throw new NotFoundException("Customer");
		}
		return new CustomerOrdersResponse(orders.totalSpentBy(customerId).setScale(2),
				search(new OrderSearch(null, null, false, null, customerId), page));
	}

	@Override
	@Transactional(readOnly = true)
	public OrderResponse get(Long id) {
		return OrderMapper.toResponse(orders.findById(id).orElseThrow(() -> new NotFoundException("Order")));
	}

	@Override
	public OrderResponse create(OrderCreateRequest request) {
		Optional<Order> earlier = orders.findByRequestKey(request.requestKey());
		if (earlier.isPresent()) {
			return OrderMapper.toResponse(earlier.get());
		}
		Order order = new Order(request.orderType(), request.requestKey(), currentUser());
		SettingsResponse current = settings.get();
		boolean hasServiceCharge = request.orderType() == OrderType.DINE_IN ? current.serviceChargeOnDineIn()
				: current.serviceChargeOnTakeaway();
		order.setRates(hasServiceCharge ? current.serviceChargeRate() : BigDecimal.ZERO,
				current.vatRegistered() ? current.vatRate() : BigDecimal.ZERO, current.pricesIncludeServiceCharge(),
				current.pricesIncludeVat());
		setDetails(order, request.tableRef(), request.customerId());
		for (OrderCreateRequest.Line line : request.lines()) {
			order.addLine(sellableItem(line.itemId()), line.quantity(), line.notes(), null);
		}
		order.setTotals(calculate(order));
		return save(order);
	}

	@Override
	public OrderResponse updateDetails(Long id, OrderDetailsRequest request) {
		Order order = lockOpen(id);
		setDetails(order, request.tableRef(), request.customerId());
		return save(order);
	}

	@Override
	public OrderResponse addLine(Long id, OrderLineAddRequest request) {
		Order order = lockOpen(id);
		UUID key = request.requestKey();
		if (order.getLines().stream().anyMatch(line -> key.equals(line.getRequestKey()))) {
			return OrderMapper.toResponse(order);
		}
		if (order.getLines().size() >= MAX_LINES) {
			throw new InvalidFieldException("itemId", "An order can have at most " + MAX_LINES + " lines.");
		}
		order.addLine(sellableItem(request.itemId()), request.quantity(), request.notes(), key);
		recalculate(order, null);
		return save(order);
	}

	@Override
	public OrderResponse updateLine(Long id, Long lineId, OrderLineUpdateRequest request, String device) {
		Approver approver = checkApproval(request.approval(), device);
		Order order = lockOpen(id);
		OrderLine line = pendingLine(order, lineId);
		line.setQuantity(request.quantity());
		line.setNotes(request.notes());
		recalculate(order, approver);
		return save(order);
	}

	@Override
	public OrderResponse removeLine(Long id, Long lineId, OrderLineRemoveRequest request, String device) {
		Approver approver = checkApproval(request == null ? null : request.approval(), device);
		Order order = lockOpen(id);
		order.removeLine(pendingLine(order, lineId));
		recalculate(order, approver);
		return save(order);
	}

	@Override
	public OrderResponse discountOrder(Long id, DiscountRequest request, String device) {
		Approver approver = checkApproval(request.approval(), device);
		Order order = lockOpen(id);
		BigDecimal linesTotal = order.getGrossSubtotal().subtract(order.getLineDiscountTotal());
		Object before = OrderMapper.toResponse(order.getDiscount(), order.getOrderDiscountAmount());
		order.setDiscount(toDiscount(request, linesTotal));
		approveDiscount(order, order.getDiscount(), approver);
		OrderResponse saved = save(order);
		audit.record(AuditAction.DISCOUNT_CHANGED, id, before, saved.discount());
		return saved;
	}

	@Override
	public OrderResponse discountLine(Long id, Long lineId, DiscountRequest request, String device) {
		Approver approver = checkApproval(request.approval(), device);
		Order order = lockOpen(id);
		OrderLine line = findLine(order, lineId);
		if (line.getStatus() == OrderLineStatus.CANCELLED) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS, "This line was cancelled.");
		}
		LineDiscount before = LineDiscount.of(line);
		line.setDiscount(toDiscount(request, OrderCalculator.grossOf(line.getUnitPrice(), line.getQuantity())));
		approveDiscount(order, line.getDiscount(), approver);
		OrderResponse saved = save(order);
		audit.record(AuditAction.DISCOUNT_CHANGED, id, before, LineDiscount.of(line));
		return saved;
	}

	@Override
	public OrderResponse cancel(Long id, OrderCancelRequest request) {
		Order order = lock(id);
		if (order.getStatus() == OrderStatus.CANCELLED) {
			return OrderMapper.toResponse(order);
		}
		if (order.getStatus() != OrderStatus.DRAFT) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS, "Only an order that is not sent can be cancelled here.");
		}
		order.cancel(request.reason(), currentUser(), clock.instant());
		OrderResponse saved = save(order);
		audit.record(AuditAction.ORDER_CANCELLED, id, null, saved);
		return saved;
	}

	/** What the audit log keeps for a discount on one line */
	private record LineDiscount(Long lineId, String itemName, OrderResponse.Discount discount) {

		static LineDiscount of(OrderLine line) {
			return new LineDiscount(line.getId(), line.getItemName(),
					OrderMapper.toResponse(line.getDiscount(), line.getDiscountAmount()));
		}

	}

	private Order lock(Long id) {
		return orders.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Order"));
	}

	private Order lockOpen(Long id) {
		Order order = lock(id);
		if (!order.isOpen()) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS,
					"This order is " + order.getStatus().name().toLowerCase() + ", so it cannot be changed.");
		}
		return order;
	}

	private static OrderLine findLine(Order order, Long lineId) {
		return order.getLines()
			.stream()
			.filter(line -> line.getId().equals(lineId))
			.findFirst()
			.orElseThrow(() -> new NotFoundException("Order line"));
	}

	/** Lines already sent cannot be edited (ORD-03). */
	private static OrderLine pendingLine(Order order, Long lineId) {
		OrderLine line = findLine(order, lineId);
		if (line.getStatus() != OrderLineStatus.PENDING) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS,
					line.getItemName() + " was already sent to the kitchen, so it cannot be changed.");
		}
		return line;
	}

	private Item sellableItem(Long itemId) {
		Item item = items.findById(itemId)
			.orElseThrow(() -> new InvalidFieldException("itemId", "This item does not exist."));
		String problem = null;
		if (!item.isActive()) {
			problem = " is no longer on the menu.";
		}
		else if (!item.isAvailable()) {
			problem = " is sold out.";
		}
		else if (recipeLines.findItemIdsWithRecipe(List.of(itemId)).isEmpty()) {
			problem = " has no recipe yet, so it cannot be sold.";
		}
		if (problem != null) {
			throw new ApiException(ErrorCode.ITEM_NOT_SELLABLE, item.getName() + problem);
		}
		return item;
	}

	private void setDetails(Order order, String tableRef, Long customerId) {
		order.setTableRef(order.getOrderType() == OrderType.DINE_IN ? tableRef : null);
		Customer current = order.getCustomer();
		if (customerId == null) {
			order.setCustomer(null);
		}
		else if (current == null || !current.getId().equals(customerId)) {
			order.setCustomer(customers.findById(customerId)
				.filter(Customer::isActive)
				.orElseThrow(() -> new InvalidFieldException("customerId", "This customer does not exist.")));
		}
	}

	private Discount toDiscount(DiscountRequest request, BigDecimal appliesTo) {
		if (request.type() == null && request.value() == null) {
			return null;
		}
		if (request.type() == null) {
			throw new InvalidFieldException("type", "Choose a percentage or an amount.");
		}
		if (request.value() == null) {
			throw new InvalidFieldException("value", "Enter the discount.");
		}
		if (request.type() == DiscountType.PERCENT && request.value().compareTo(HUNDRED) > 0) {
			throw new InvalidFieldException("value", "A discount cannot be more than 100%.");
		}
		if (request.type() == DiscountType.AMOUNT && request.value().compareTo(appliesTo) > 0) {
			throw new InvalidFieldException("value",
					"A discount cannot be more than the amount it applies to, Rs. " + appliesTo + ".");
		}
		return new Discount(request.type(), request.value().setScale(2), request.reason(), currentUser());
	}

	/** @return null when a cashier sent no approval. Whether one is needed is known only once the order is locked. */
	private Approver checkApproval(ApprovalRequest approval, String device) {
		return approval == null && !CurrentUser.get().isAdmin() ? null : approvals.check(approval, device);
	}

	/**
	 * After a discount was set or removed. A cashier needs approval when this takes all discounts together above their
	 * limit (DIS-07), but not for making them smaller.
	 */
	private void approveDiscount(Order order, Discount changed, Approver approver) {
		BigDecimal before = discountPercent(order);
		BigDecimal limit = settings.get().cashierDiscountLimit();
		Result result = calculate(order);
		if (result.discountExceeds(limit) && result.discountExceeds(before)) {
			if (changed.getReason() == null) {
				throw new InvalidFieldException("reason", "Give a reason for a discount above " + limit + "%.");
			}
			changed.setApproval(approve(order, result, approver, changed.getReason(), limit));
		}
		else if (order.getDiscountApprovedPercent() != null) {
			order.setDiscountApprovedPercent(order.getDiscountApprovedPercent().min(result.discountPercent()));
		}
		order.setTotals(result);
	}

	/**
	 * After lines changed. A fixed discount on a smaller order is a larger percentage, so it can go above the limit without
	 * being touched. That needs approval too, unless this much was already approved.
	 */
	private void recalculate(Order order, Approver approver) {
		BigDecimal before = discountPercent(order);
		BigDecimal limit = settings.get().cashierDiscountLimit();
		BigDecimal approved = Optional.ofNullable(order.getDiscountApprovedPercent()).orElse(BigDecimal.ZERO);
		Result result = calculate(order);
		if (result.discountExceeds(limit) && result.discountExceeds(before) && result.discountExceeds(approved)) {
			approve(order, result, approver, "The order became smaller, so its discount is a larger share.", limit);
		}
		order.setTotals(result);
	}

	private Approval approve(Order order, Result result, Approver approver, String reason, BigDecimal limit) {
		if (approver == null) {
			throw new ApiException(ErrorCode.APPROVAL_REQUIRED, "The discounts would be " + result.discountPercent()
					+ "% of the order. An admin must approve more than " + limit + "%.");
		}
		order.setDiscountApprovedPercent(result.discountPercent());
		return approvals.record(ApprovalAction.DISCOUNT, order, approver, reason);
	}

	/** Of the totals last saved */
	private static BigDecimal discountPercent(Order order) {
		return OrderCalculator.percentOf(order.getLineDiscountTotal().add(order.getOrderDiscountAmount()),
				order.getGrossSubtotal());
	}

	private static Result calculate(Order order) {
		Result result = OrderCalculator.calculate(
				order.chargedLines()
					.stream()
					.map(line -> new OrderCalculator.Line(line.getUnitPrice(), line.getQuantity(),
							forCalculation(line.getDiscount())))
					.toList(),
				forCalculation(order.getDiscount()), new Rates(order.getServiceChargeRate(), order.getVatRate(),
						order.isPricesIncludeServiceCharge(), order.isPricesIncludeVat()));
		if (result.grossSubtotal().max(result.total()).compareTo(MAX_MONEY) > 0) {
			throw new InvalidFieldException("quantity", "The order total would be too large.");
		}
		return result;
	}

	private static OrderCalculator.Discount forCalculation(Discount discount) {
		return discount == null ? null : new OrderCalculator.Discount(discount.getType(), discount.getValue());
	}

	private OrderResponse save(Order order) {
		return OrderMapper.toResponse(orders.saveAndFlush(order));
	}

	private Instant startOf(LocalDate date) {
		return date.atStartOfDay(clock.getZone()).toInstant();
	}

	private User currentUser() {
		return users.getReferenceById(CurrentUser.get().id());
	}

}
