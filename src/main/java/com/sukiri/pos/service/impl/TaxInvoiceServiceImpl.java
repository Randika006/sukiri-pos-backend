package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.KotMapper;
import com.sukiri.pos.dto.request.TaxInvoiceRequest;
import com.sukiri.pos.dto.response.SettingsResponse;
import com.sukiri.pos.dto.response.TaxInvoiceResponse;
import com.sukiri.pos.entity.DocumentType;
import com.sukiri.pos.entity.NumberCounter;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderStatus;
import com.sukiri.pos.entity.Payment;
import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.TaxInvoice;
import com.sukiri.pos.entity.TaxInvoice.Party;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.repo.NumberCounterRepository;
import com.sukiri.pos.repo.OrderRepository;
import com.sukiri.pos.repo.PaymentRepository;
import com.sukiri.pos.repo.PrintJobRepository;
import com.sukiri.pos.repo.TaxInvoiceRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.SettingsService;
import com.sukiri.pos.service.TaxInvoiceService;
import com.sukiri.pos.service.printing.PrintQueue;
import com.sukiri.pos.service.printing.TaxInvoiceLayout;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Follows section 20 of the VAT Act and Gazette 2481/22. Sources are in spec section 16. */
@Service
@Transactional
class TaxInvoiceServiceImpl implements TaxInvoiceService {

	/** TAX-02 */
	private static final int DAYS_TO_ISSUE = 28;

	/** The gazette asks for a code with at least one digit. There is one branch (TAX-08). */
	private static final String BRANCH = "SH01";

	private static final DateTimeFormatter YEAR_AND_MONTH = DateTimeFormatter.ofPattern("yyMMM", Locale.ENGLISH);

	private final LockedOrders locked;

	private final OrderRepository orders;

	private final PaymentRepository payments;

	private final TaxInvoiceRepository invoices;

	private final NumberCounterRepository counters;

	private final PrintJobRepository printJobs;

	private final PrintQueue printQueue;

	private final TaxInvoiceLayout layout;

	private final SettingsService settings;

	private final UserRepository users;

	private final Clock clock;

	TaxInvoiceServiceImpl(LockedOrders locked, OrderRepository orders, PaymentRepository payments,
			TaxInvoiceRepository invoices, NumberCounterRepository counters, PrintJobRepository printJobs,
			PrintQueue printQueue, TaxInvoiceLayout layout, SettingsService settings, UserRepository users,
			Clock clock) {
		this.locked = locked;
		this.orders = orders;
		this.payments = payments;
		this.invoices = invoices;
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
	public Optional<TaxInvoiceResponse> ofOrder(Long orderId) {
		if (!orders.existsById(orderId)) {
			throw new NotFoundException("Order");
		}
		return invoices.findByOrderId(orderId)
			.map(invoice -> toResponse(invoice,
					printJobs.findFirstByOrderIdAndDocumentTypeOrderByIdDesc(orderId, DocumentType.TAX_INVOICE)));
	}

	@Override
	public TaxInvoiceResponse issue(Long orderId, TaxInvoiceRequest request) {
		Order order = locked.any(orderId);
		if (invoices.findByOrderId(orderId).isPresent()) {
			return ofOrder(orderId).orElseThrow();
		}
		LocalDate today = LocalDate.now(clock);
		SettingsResponse business = settings.get();
		checkAllowed(order, business, today);
		if (request.buyerTin() == null && !request.governmentBody()) {
			throw new InvalidFieldException("buyerTin", "Enter the buyer's TIN. Only a government body may have none.");
		}
		Payment payment = payments.findByOrderId(orderId).orElseThrow();
		String number = YEAR_AND_MONTH.format(today).toUpperCase(Locale.ENGLISH) + "_" + BRANCH + "_"
				+ counters.findForUpdate(NumberCounter.TAX_INVOICE).take();
		TaxInvoice invoice = invoices.saveAndFlush(new TaxInvoice(payment, number, today,
				new Party(business.tin(), business.businessName(), business.address()), business.phone(),
				new Party(request.buyerTin(), request.buyerName(), request.buyerAddress()), request.governmentBody(),
				currentUser(), clock.instant()));
		return toResponse(invoice, print(invoice, null));
	}

	/** TAX-02 and TAX-03 */
	private static void checkAllowed(Order order, SettingsResponse business, LocalDate today) {
		String problem = null;
		if (order.getStatus() == OrderStatus.VOIDED) {
			problem = "This order was voided, so it cannot have a tax invoice.";
		}
		else if (order.getStatus() != OrderStatus.PAID) {
			problem = "A tax invoice can be issued only after the order is paid.";
		}
		else if (!business.vatRegistered()) {
			problem = "Only a VAT-registered business can issue a tax invoice.";
		}
		else if (order.getVatRate().signum() == 0) {
			problem = "No VAT was charged on this order, so it cannot have a tax invoice.";
		}
		else if (business.tin() == null || business.address() == null) {
			problem = "An admin must first enter the TIN and address of the business in Settings.";
		}
		else if (order.getBusinessDate().plusDays(DAYS_TO_ISSUE).isBefore(today)) {
			problem = "A tax invoice must be issued within " + DAYS_TO_ISSUE + " days of the sale. That time is over.";
		}
		if (problem != null) {
			throw new ApiException(ErrorCode.TAX_INVOICE_NOT_ALLOWED, problem);
		}
	}

	@Override
	public TaxInvoiceResponse printCopy(Long orderId) {
		locked.any(orderId);
		TaxInvoice invoice = invoices.findByOrderId(orderId).orElseThrow(() -> new NotFoundException("Tax invoice"));
		return toResponse(invoice,
				print(invoice, invoice.getCancelledAt() == null ? TaxInvoiceLayout.COPY : TaxInvoiceLayout.CANCELLED));
	}

	private PrintJob print(TaxInvoice invoice, String heading) {
		return printQueue.add(PrintJob.ofTaxInvoice(invoice, heading, layout.render(invoice, heading), currentUser(),
				clock.instant()));
	}

	private static TaxInvoiceResponse toResponse(TaxInvoice invoice, PrintJob lastPrint) {
		return new TaxInvoiceResponse(invoice.getInvoiceNumber(), invoice.getInvoiceDate(), invoice.getSupplyDate(),
				invoice.getBuyerTin(), invoice.getBuyerName(), invoice.getBuyerAddress(), invoice.getValueOfSupply(),
				invoice.getVat(), invoice.getTotal(), invoice.getIssuedBy().getFullName(), invoice.getCancelledAt(),
				KotMapper.toResponse(lastPrint));
	}

	private User currentUser() {
		return users.getReferenceById(CurrentUser.get().id());
	}

}
