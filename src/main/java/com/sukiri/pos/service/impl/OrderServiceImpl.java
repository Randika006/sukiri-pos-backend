package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.OrderMapper;
import com.sukiri.pos.dto.request.DiscountRequest;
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
import com.sukiri.pos.exceptions.StaleDataException;
import com.sukiri.pos.repo.CustomerRepository;
import com.sukiri.pos.repo.ItemRepository;
import com.sukiri.pos.repo.OrderRepository;
import com.sukiri.pos.repo.RecipeLineRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.ApprovalService.Approver;
import com.sukiri.pos.service.AuditService;
import com.sukiri.pos.service.OrderService;
import com.sukiri.pos.service.SettingsService;
import com.sukiri.pos.service.calculation.OrderCalculator;
import com.sukiri.pos.service.printing.MoneyText;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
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

	private static final BigDecimal HUNDRED = new BigDecimal("100");

	private final OrderRepository orders;

	private final ItemRepository items;

	private final RecipeLineRepository recipeLines;

	private final CustomerRepository customers;

	private final UserRepository users;

	private final SettingsService settings;

	private final OrderPricing pricing;

	private final LockedOrders locked;

	private final AuditService audit;

	private final Clock clock;

	OrderServiceImpl(OrderRepository orders, ItemRepository items, RecipeLineRepository recipeLines,
			CustomerRepository customers, UserRepository users, SettingsService settings, OrderPricing pricing,
			LockedOrders locked, AuditService audit, Clock clock) {
		this.orders = orders;
		this.items = items;
		this.recipeLines = recipeLines;
		this.customers = customers;
		this.users = users;
		this.settings = settings;
		this.pricing = pricing;
		this.locked = locked;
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
	@Transactional(readOnly = true)
	public Optional<OrderResponse> findByRequestKey(UUID requestKey) {
		return orders.findByRequestKey(requestKey).map(OrderMapper::toResponse);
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
		order.setTotals(OrderPricing.calculate(order));
		return save(order);
	}

	@Override
	public OrderResponse updateDetails(Long id, OrderDetailsRequest request) {
		Order order = locked.open(id);
		if (request.before() != null) {
			Long customerId = order.getCustomer() == null ? null : order.getCustomer().getId();
			StaleDataException.checkSame(Objects.equals(order.getTableRef(), request.before().tableRef())
					&& Objects.equals(customerId, request.before().customerId()));
		}
		if (order.getStatus() == OrderStatus.SENT && order.getTableRef() != null && request.tableRef() == null) {
			throw new InvalidFieldException("tableRef", "The kitchen already has this order, so it needs a table.");
		}
		setDetails(order, request.tableRef(), request.customerId());
		return save(order);
	}

	@Override
	public OrderResponse addLine(Long id, OrderLineAddRequest request) {
		Order order = locked.open(id);
		UUID key = request.requestKey();
		if (order.getLines().stream().anyMatch(line -> key.equals(line.getRequestKey()))) {
			return OrderMapper.toResponse(order);
		}
		if (order.getLines().size() >= MAX_LINES) {
			throw new InvalidFieldException("itemId", "An order can have at most " + MAX_LINES + " lines.");
		}
		order.addLine(sellableItem(request.itemId()), request.quantity(), request.notes(), key);
		pricing.recalculate(order, null);
		return save(order);
	}

	@Override
	public OrderResponse updateLine(Long id, Long lineId, OrderLineUpdateRequest request, String device) {
		Approver approver = pricing.checkApproval(request.approval(), device);
		Order order = locked.open(id);
		OrderLine line = pendingLine(order, lineId);
		if (request.before() != null) {
			StaleDataException.checkSame(line.getQuantity() == request.before().quantity()
					&& Objects.equals(line.getNotes(), request.before().notes()));
		}
		if (request.quantity() > line.getQuantity()) {
			sellableItem(line.getItem().getId());
		}
		line.setQuantity(request.quantity());
		line.setNotes(request.notes());
		pricing.recalculate(order, approver);
		return save(order);
	}

	@Override
	public OrderResponse removeLine(Long id, Long lineId, OrderLineRemoveRequest request, String device) {
		Approver approver = pricing.checkApproval(request == null ? null : request.approval(), device);
		Order order = locked.open(id);
		order.removeLine(pendingLine(order, lineId));
		pricing.recalculate(order, approver);
		return save(order);
	}

	@Override
	public OrderResponse discountOrder(Long id, DiscountRequest request, String device) {
		Approver approver = pricing.checkApproval(request.approval(), device);
		Order order = locked.open(id);
		BigDecimal linesTotal = order.getGrossSubtotal().subtract(order.getLineDiscountTotal());
		Object before = OrderMapper.toResponse(order.getDiscount(), order.getOrderDiscountAmount());
		Discount earlier = order.getDiscount();
		order.setDiscount(toDiscount(request, linesTotal));
		pricing.approveDiscount(order, earlier, order.getDiscount(), approver);
		OrderResponse saved = save(order);
		audit.record(AuditAction.DISCOUNT_CHANGED, id, before, saved.discount());
		return saved;
	}

	@Override
	public OrderResponse discountLine(Long id, Long lineId, DiscountRequest request, String device) {
		Approver approver = pricing.checkApproval(request.approval(), device);
		Order order = locked.open(id);
		OrderLine line = LockedOrders.line(order, lineId);
		if (line.getStatus() == OrderLineStatus.CANCELLED) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS, "This line was cancelled.");
		}
		LineDiscount before = LineDiscount.of(line);
		Discount earlier = line.getDiscount();
		line.setDiscount(toDiscount(request, OrderCalculator.grossOf(line.getUnitPrice(), line.getQuantity())));
		pricing.approveDiscount(order, earlier, line.getDiscount(), approver);
		OrderResponse saved = save(order);
		audit.record(AuditAction.DISCOUNT_CHANGED, id, before, LineDiscount.of(line));
		return saved;
	}

	/** What the audit log keeps for a discount on one line */
	private record LineDiscount(Long lineId, String itemName, OrderResponse.Discount discount) {

		static LineDiscount of(OrderLine line) {
			return new LineDiscount(line.getId(), line.getItemName(),
					OrderMapper.toResponse(line.getDiscount(), line.getDiscountAmount()));
		}

	}

	/** Lines already sent cannot be edited (ORD-03). */
	private static OrderLine pendingLine(Order order, Long lineId) {
		OrderLine line = LockedOrders.line(order, lineId);
		if (line.getStatus() != OrderLineStatus.PENDING) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS,
					line.getItemName() + " was already sent to the kitchen, so it cannot be changed.");
		}
		return line;
	}

	private Item sellableItem(Long itemId) {
		Item item = items.findById(itemId)
			.orElseThrow(() -> new InvalidFieldException("itemId", "This item does not exist."));
		SellableItems.check(item, !recipeLines.findItemIdsWithRecipe(List.of(itemId)).isEmpty());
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
					"A discount cannot be more than the amount it applies to, " + MoneyText.format(appliesTo) + ".");
		}
		return new Discount(request.type(), request.value().setScale(2), request.reason(), currentUser());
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
