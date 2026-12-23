package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.BillMapper;
import com.sukiri.pos.dto.mapper.OrderMapper;
import com.sukiri.pos.dto.request.PaymentRequest;
import com.sukiri.pos.dto.response.BillResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.entity.Bill;
import com.sukiri.pos.entity.CashShift;
import com.sukiri.pos.entity.DocumentType;
import com.sukiri.pos.entity.NumberCounter;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderLineStatus;
import com.sukiri.pos.entity.OrderStatus;
import com.sukiri.pos.entity.Payment;
import com.sukiri.pos.entity.PaymentMethod;
import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.ShiftStatus;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.repo.BillRepository;
import com.sukiri.pos.repo.CashShiftRepository;
import com.sukiri.pos.repo.NumberCounterRepository;
import com.sukiri.pos.repo.OrderRepository;
import com.sukiri.pos.repo.PaymentRepository;
import com.sukiri.pos.repo.PrintJobRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.BillingService;
import com.sukiri.pos.service.SettingsService;
import com.sukiri.pos.service.printing.BillHeading;
import com.sukiri.pos.service.printing.BillLayout;
import com.sukiri.pos.service.printing.PrintQueue;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Locks the order first, then the shift, then the bill counter. */
@Service
@Transactional
class BillingServiceImpl implements BillingService {

	private final OrderRepository orders;

	private final LockedOrders locked;

	private final BillRepository bills;

	private final PaymentRepository payments;

	private final CashShiftRepository shifts;

	private final NumberCounterRepository counters;

	private final PrintJobRepository printJobs;

	private final PrintQueue printQueue;

	private final BillLayout layout;

	private final SettingsService settings;

	private final UserRepository users;

	private final Clock clock;

	BillingServiceImpl(OrderRepository orders, LockedOrders locked, BillRepository bills, PaymentRepository payments,
			CashShiftRepository shifts, NumberCounterRepository counters, PrintJobRepository printJobs,
			PrintQueue printQueue, BillLayout layout, SettingsService settings, UserRepository users, Clock clock) {
		this.orders = orders;
		this.locked = locked;
		this.bills = bills;
		this.payments = payments;
		this.shifts = shifts;
		this.counters = counters;
		this.printJobs = printJobs;
		this.printQueue = printQueue;
		this.layout = layout;
		this.settings = settings;
		this.users = users;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<BillResponse> ofOrder(Long orderId) {
		if (!orders.existsById(orderId)) {
			throw new NotFoundException("Order");
		}
		return bills.findByOrderId(orderId)
			.map(bill -> BillMapper.toResponse(bill,
					printJobs.findFirstByOrderIdAndDocumentTypeOrderByIdDesc(orderId, DocumentType.BILL),
					payments.findByOrderId(orderId).orElse(null)));
	}

	@Override
	public BillResponse print(Long orderId) {
		Order order = locked.any(orderId);
		if (order.getStatus() == OrderStatus.CANCELLED) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS, "This order was cancelled, so it has no bill.");
		}
		if (order.isOpen()) {
			checkComplete(order);
		}
		Payment payment = payments.findByOrderId(orderId).orElse(null);
		Bill bill = findOrCreate(order);
		return BillMapper.toResponse(bill, print(bill, payment), payment);
	}

	@Override
	public OrderResponse pay(Long orderId, PaymentRequest request) {
		Order order = locked.any(orderId);
		if (order.getStatus() == OrderStatus.PAID) {
			boolean repeated = payments.findByOrderId(orderId)
				.filter(payment -> payment.getRequestKey().equals(request.requestKey()))
				.isPresent();
			if (repeated) {
				return OrderMapper.toResponse(order);
			}
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS, "This order is already paid.");
		}
		LockedOrders.checkOpen(order);
		checkComplete(order);
		if (order.getTotal().compareTo(request.expectedTotal()) != 0) {
			throw new ApiException(ErrorCode.TOTAL_CHANGED,
					"The order was changed on another till. Check the new total, then take the payment.");
		}
		if (request.method() == PaymentMethod.CASH) {
			if (request.cashReceived() == null) {
				throw new InvalidFieldException("cashReceived", "Enter the cash received.");
			}
			if (request.cashReceived().compareTo(order.getTotal()) < 0) {
				throw new InvalidFieldException("cashReceived", "This is less than the total.");
			}
		}
		CashShift shift = openShift();

		order.pay(clock.instant(), LocalDate.now(clock));
		orders.saveAndFlush(order);
		Payment payment = payments.save(request.method() == PaymentMethod.CASH
				? Payment.inCash(order, shift, request.cashReceived().setScale(2), request.requestKey(), currentUser())
				: Payment.byCard(order, shift, request.cardReference(), request.requestKey(), currentUser()));
		print(findOrCreate(order), payment);
		return OrderMapper.toResponse(order);
	}

	/** Everything must be with the kitchen before the customer is asked to pay (ORD-05). */
	private static void checkComplete(Order order) {
		if (!order.linesWith(OrderLineStatus.PENDING).isEmpty()) {
			throw new ApiException(ErrorCode.PENDING_LINES,
					"Some items were not sent to the kitchen yet. Send or remove them first.");
		}
		if (order.chargedLines().isEmpty()) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS,
					"Everything on this order was cancelled, so there is nothing to pay. Cancel the order.");
		}
	}

	/** SHF-01 and SHF-08 */
	private CashShift openShift() {
		CashShift shift = shifts.findCurrentOfForUpdate(CurrentUser.get().id())
			.filter(current -> current.getStatus() == ShiftStatus.OPEN)
			.orElseThrow(() -> new ApiException(ErrorCode.NO_OPEN_SHIFT, "Open a shift before you take a payment."));
		if (shift.getBusinessDate().isBefore(LocalDate.now(clock))) {
			throw new ApiException(ErrorCode.NO_OPEN_SHIFT,
					"Your shift is from an earlier day. Close it and open a new one before you take a payment.");
		}
		return shift;
	}

	private Bill findOrCreate(Order order) {
		return bills.findByOrderId(order.getId())
			.orElseGet(() -> bills.save(new Bill(order, counters.findForUpdate(NumberCounter.BILL).take(),
					clock.instant())));
	}

	private PrintJob print(Bill bill, Payment payment) {
		Instant now = clock.instant();
		User user = currentUser();
		BillHeading heading = BillHeading.of(bill);
		String text = layout.render(bill, payment, heading, settings.get(), user, now);
		bill.printed(now);
		bills.saveAndFlush(bill);
		return printQueue.add(PrintJob.ofBill(bill.getOrder(), heading.name(), text, user, now));
	}

	private User currentUser() {
		return users.getReferenceById(CurrentUser.get().id());
	}

}
