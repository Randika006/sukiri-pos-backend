package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.BillMapper;
import com.sukiri.pos.dto.mapper.OrderMapper;
import com.sukiri.pos.dto.request.KotSendRequest;
import com.sukiri.pos.dto.request.OrderVoidRequest;
import com.sukiri.pos.dto.request.PaymentRequest;
import com.sukiri.pos.dto.response.BillPreviewResponse;
import com.sukiri.pos.dto.response.BillResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.entity.Approval;
import com.sukiri.pos.entity.ApprovalAction;
import com.sukiri.pos.entity.AuditAction;
import com.sukiri.pos.entity.Bill;
import com.sukiri.pos.entity.CashShift;
import com.sukiri.pos.entity.DocumentType;
import com.sukiri.pos.entity.NumberCounter;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderLineStatus;
import com.sukiri.pos.entity.OrderStatus;
import com.sukiri.pos.entity.OrderType;
import com.sukiri.pos.entity.OrderVoid;
import com.sukiri.pos.entity.Payment;
import com.sukiri.pos.entity.PaymentMethod;
import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.repo.BillRepository;
import com.sukiri.pos.repo.NumberCounterRepository;
import com.sukiri.pos.repo.OrderRepository;
import com.sukiri.pos.repo.OrderVoidRepository;
import com.sukiri.pos.repo.PaymentRepository;
import com.sukiri.pos.repo.PrintJobRepository;
import com.sukiri.pos.repo.TaxInvoiceRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.ApprovalService;
import com.sukiri.pos.service.ApprovalService.Approver;
import com.sukiri.pos.service.AuditService;
import com.sukiri.pos.service.BillingService;
import com.sukiri.pos.service.KotService;
import com.sukiri.pos.service.SettingsService;
import com.sukiri.pos.service.printing.BillHeading;
import com.sukiri.pos.service.printing.BillLayout;
import com.sukiri.pos.service.printing.PrintQueue;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Locks the order first, then ingredients if it also sends the order, then the shift, then the bill counter. */
@Service
@Transactional
class BillingServiceImpl implements BillingService {

	private final OrderRepository orders;

	private final LockedOrders locked;

	private final KotService kots;

	private final BillRepository bills;

	private final PaymentRepository payments;

	private final OrderVoidRepository voids;

	private final TaxInvoiceRepository taxInvoices;

	private final ShiftDrawer drawer;

	private final OrderPricing pricing;

	private final ApprovalService approvals;

	private final AuditService audit;

	private final NumberCounterRepository counters;

	private final PrintJobRepository printJobs;

	private final PrintQueue printQueue;

	private final BillLayout layout;

	private final SettingsService settings;

	private final UserRepository users;

	private final Clock clock;

	BillingServiceImpl(OrderRepository orders, LockedOrders locked, KotService kots, BillRepository bills, PaymentRepository payments,
			OrderVoidRepository voids, TaxInvoiceRepository taxInvoices, ShiftDrawer drawer, OrderPricing pricing,
			ApprovalService approvals, AuditService audit, NumberCounterRepository counters, PrintJobRepository printJobs, PrintQueue printQueue,
			BillLayout layout, SettingsService settings, UserRepository users, Clock clock) {
		this.orders = orders;
		this.locked = locked;
		this.kots = kots;
		this.bills = bills;
		this.payments = payments;
		this.voids = voids;
		this.taxInvoices = taxInvoices;
		this.drawer = drawer;
		this.pricing = pricing;
		this.approvals = approvals;
		this.audit = audit;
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
					payments.findByOrderId(orderId).orElse(null), voids.findByOrderId(orderId).orElse(null)));
	}

	@Override
	@Transactional(readOnly = true)
	public BillPreviewResponse preview(Long orderId) {
		Order order = orders.findById(orderId).orElseThrow(() -> new NotFoundException("Order"));
		checkHasBill(order);
		Instant now = clock.instant();
		Bill bill = bills.findByOrderId(orderId).orElseGet(() -> new Bill(order, BillLayout.NO_NUMBER, now));
		return new BillPreviewResponse(layout.render(bill, payments.findByOrderId(orderId).orElse(null),
				BillHeading.of(bill), settings.get(), currentUser(), now));
	}

	@Override
	public BillResponse print(Long orderId) {
		Order order = locked.any(orderId);
		checkHasBill(order);
		Payment payment = payments.findByOrderId(orderId).orElse(null);
		Bill bill = findOrCreate(order);
		return BillMapper.toResponse(bill, print(bill, payment), payment, voids.findByOrderId(orderId).orElse(null));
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
		if (request.sendToKitchen()) {
			if (order.getOrderType() != OrderType.TAKEAWAY) {
				throw new ApiException(ErrorCode.INVALID_ORDER_STATUS,
						"Only a takeaway order can be paid before the kitchen has it. Send this order first.");
			}
		}
		else {
			checkComplete(order);
		}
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
		if (request.sendToKitchen()) {
			// Any failure from here on also undoes the ticket and its stock, because it is one transaction.
			if (!order.linesWith(OrderLineStatus.PENDING).isEmpty()) {
				kots.send(orderId, new KotSendRequest(request.requestKey()));
			}
			checkComplete(order);
		}
		CashShift shift = drawer.lockOpenShift("take a payment");

		order.pay(clock.instant(), LocalDate.now(clock));
		orders.saveAndFlush(order);
		Payment payment = payments.save(request.method() == PaymentMethod.CASH
				? Payment.inCash(order, shift, request.cashReceived().setScale(2), request.requestKey(), currentUser())
				: Payment.byCard(order, shift, request.cardReference(), request.requestKey(), currentUser()));
		print(findOrCreate(order), payment);
		return OrderMapper.toResponse(order);
	}

	@Override
	public OrderResponse voidOrder(Long orderId, OrderVoidRequest request, String device) {
		Approver approver = pricing.checkApproval(request.approval(), device);
		Order order = locked.any(orderId);
		if (order.getStatus() == OrderStatus.VOIDED) {
			boolean repeated = voids.findByOrderId(orderId)
				.filter(earlier -> earlier.getRequestKey().equals(request.requestKey()))
				.isPresent();
			if (repeated) {
				return OrderMapper.toResponse(order);
			}
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS, "This order was already voided.");
		}
		if (order.getStatus() != OrderStatus.PAID) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS, "Only a paid order can be voided.");
		}
		// Read the clock only now, because waiting for the lock may have taken it past midnight (VOID-04).
		Instant now = clock.instant();
		if (!LocalDate.ofInstant(now, clock.getZone()).equals(order.getBusinessDate())) {
			throw new ApiException(ErrorCode.VOID_WINDOW_CLOSED,
					"An order can be voided only on the day it was paid. That day is over, also for admins.");
		}
		if (approver == null) {
			throw new ApiException(ErrorCode.APPROVAL_REQUIRED, "An admin must approve voiding a paid order.");
		}
		Payment payment = payments.findByOrderId(orderId).orElseThrow();
		CashShift shift = drawer.lockOpenShift("void an order");
		// The message must not say how much there should be (SHF-05).
		if (payment.getMethod() == PaymentMethod.CASH && payment.getAmount().compareTo(drawer.of(shift).expected()) > 0) {
			throw new ApiException(ErrorCode.NOT_ENOUGH_CASH,
					"Your drawer should not hold enough cash for this refund. Record cash in first, or let the cashier who took the payment void it.");
		}

		Approval approval = approvals.record(ApprovalAction.VOID_ORDER, order, approver, request.reason());
		order.markVoided();
		orders.saveAndFlush(order);
		OrderVoid voided = voids.saveAndFlush(
				new OrderVoid(order, payment, shift, request.reason(), request.requestKey(), approval, currentUser(), now));
		taxInvoices.findByOrderId(orderId).ifPresent(invoice -> {
			invoice.cancel(now);
			taxInvoices.saveAndFlush(invoice);
		});
		audit.record(AuditAction.ORDER_VOIDED, orderId, null, new VoidedOrder(voided.getRefundAmount(),
				voided.getRefundMethod(), request.reason(), order.getNetSubtotal(), order.getFoodCost()));
		return OrderMapper.toResponse(order);
	}

	/** What the audit log keeps for a voided order */
	private record VoidedOrder(BigDecimal refundAmount, PaymentMethod refundMethod, String reason,
			BigDecimal netSubtotal, BigDecimal foodCost) {
	}

	private static void checkHasBill(Order order) {
		if (order.getStatus() == OrderStatus.CANCELLED) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS, "This order was cancelled, so it has no bill.");
		}
		if (order.isOpen()) {
			checkComplete(order);
		}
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
