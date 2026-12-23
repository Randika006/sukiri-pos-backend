package com.sukiri.pos.entity;

import com.sukiri.pos.service.calculation.OrderCalculator.LineResult;
import com.sukiri.pos.service.calculation.OrderCalculator.Result;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** The id is the order number (ORD-01). Orders are never deleted. */
@Entity
@Table(name = "orders")
public class Order extends EditableEntity {

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private OrderType orderType;

	private String tableRef;

	/** Null for a walk-in (CUS-02) */
	@ManyToOne(fetch = FetchType.LAZY)
	private Customer customer;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private OrderStatus status = OrderStatus.DRAFT;

	private UUID requestKey;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "created_by")
	private User createdBy;

	/** Zero when this order type carries no service charge */
	private BigDecimal serviceChargeRate;

	/** Zero when the business is not VAT-registered */
	private BigDecimal vatRate;

	private boolean pricesIncludeServiceCharge;

	private boolean pricesIncludeVat;

	@Embedded
	private Discount discount;

	/** The highest total discount, as a percentage, that an admin has approved for this order */
	private BigDecimal discountApprovedPercent;

	private BigDecimal grossSubtotal;

	private BigDecimal lineDiscountTotal;

	private BigDecimal orderDiscountAmount;

	private BigDecimal discountedSubtotal;

	private BigDecimal netSubtotal;

	private BigDecimal serviceCharge;

	private BigDecimal vat;

	private BigDecimal total;

	private BigDecimal grossSales;

	/** Of the lines sent and not cancelled. Never shown to cashiers. */
	private BigDecimal foodCost = BigDecimal.ZERO;

	/** Rises whenever lines or discounts change, so a bill can tell that it is out of date */
	private int revision;

	private Instant paidAt;

	/** The day of payment, which its revenue belongs to (PAY-05) */
	private LocalDate businessDate;

	private String cancelReason;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "cancelled_by")
	private User cancelledBy;

	private Instant cancelledAt;

	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<OrderLine> lines = new ArrayList<>();

	protected Order() {
	}

	public Order(OrderType orderType, UUID requestKey, User createdBy) {
		this.orderType = orderType;
		this.requestKey = requestKey;
		this.createdBy = createdBy;
	}

	public void setRates(BigDecimal serviceChargeRate, BigDecimal vatRate, boolean pricesIncludeServiceCharge,
			boolean pricesIncludeVat) {
		this.serviceChargeRate = serviceChargeRate;
		this.vatRate = vatRate;
		this.pricesIncludeServiceCharge = pricesIncludeServiceCharge;
		this.pricesIncludeVat = pricesIncludeVat;
	}

	public void addLine(Item item, int quantity, String notes, UUID requestKey) {
		lines.add(new OrderLine(this, item, quantity, notes, requestKey));
	}

	public void removeLine(OrderLine line) {
		lines.remove(line);
	}

	/** Lines that count towards the total (CALC-08) */
	public List<OrderLine> chargedLines() {
		return lines.stream().filter(line -> line.getStatus() != OrderLineStatus.CANCELLED).toList();
	}

	/** @param result worked out from {@link #chargedLines()}, in the same order */
	public void setTotals(Result result) {
		List<OrderLine> charged = chargedLines();
		for (int i = 0; i < charged.size(); i++) {
			LineResult line = result.lines().get(i);
			charged.get(i).setAmounts(line.discount(), line.total(), line.net());
		}
		grossSubtotal = result.grossSubtotal();
		lineDiscountTotal = result.lineDiscounts();
		orderDiscountAmount = result.orderDiscount();
		discountedSubtotal = result.discountedSubtotal();
		netSubtotal = result.netSubtotal();
		serviceCharge = result.serviceCharge();
		vat = result.vat();
		total = result.total();
		grossSales = result.grossSales();
		revision++;
	}

	public List<OrderLine> linesWith(OrderLineStatus wanted) {
		return lines.stream().filter(line -> line.getStatus() == wanted).toList();
	}

	public void markSent() {
		status = OrderStatus.SENT;
	}

	/** Call after lines were sent or cancelled. */
	public void updateFoodCost() {
		foodCost = linesWith(OrderLineStatus.SENT).stream()
			.map(OrderLine::getFoodCost)
			.reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	public void pay(Instant at, LocalDate date) {
		status = OrderStatus.PAID;
		paidAt = at;
		businessDate = date;
	}

	/** Takes it out of every sales figure, but keeps it visible (VOID-08). */
	public void markVoided() {
		status = OrderStatus.VOIDED;
	}

	public void cancel(String reason, User by, Instant at) {
		status = OrderStatus.CANCELLED;
		cancelReason = reason;
		cancelledBy = by;
		cancelledAt = at;
	}

	/** Not yet paid or cancelled */
	public boolean isOpen() {
		return status == OrderStatus.DRAFT || status == OrderStatus.SENT;
	}

	public OrderType getOrderType() {
		return orderType;
	}

	public String getTableRef() {
		return tableRef;
	}

	public void setTableRef(String tableRef) {
		this.tableRef = tableRef;
	}

	public Customer getCustomer() {
		return customer;
	}

	public void setCustomer(Customer customer) {
		this.customer = customer;
	}

	public OrderStatus getStatus() {
		return status;
	}

	public User getCreatedBy() {
		return createdBy;
	}

	public BigDecimal getServiceChargeRate() {
		return serviceChargeRate;
	}

	public BigDecimal getVatRate() {
		return vatRate;
	}

	public boolean isPricesIncludeServiceCharge() {
		return pricesIncludeServiceCharge;
	}

	public boolean isPricesIncludeVat() {
		return pricesIncludeVat;
	}

	public Discount getDiscount() {
		return discount;
	}

	public void setDiscount(Discount discount) {
		this.discount = discount;
	}

	public BigDecimal getDiscountApprovedPercent() {
		return discountApprovedPercent;
	}

	public void setDiscountApprovedPercent(BigDecimal discountApprovedPercent) {
		this.discountApprovedPercent = discountApprovedPercent;
	}

	public BigDecimal getGrossSubtotal() {
		return grossSubtotal;
	}

	public BigDecimal getLineDiscountTotal() {
		return lineDiscountTotal;
	}

	public BigDecimal getOrderDiscountAmount() {
		return orderDiscountAmount;
	}

	public BigDecimal getDiscountedSubtotal() {
		return discountedSubtotal;
	}

	public BigDecimal getNetSubtotal() {
		return netSubtotal;
	}

	public BigDecimal getServiceCharge() {
		return serviceCharge;
	}

	public BigDecimal getVat() {
		return vat;
	}

	public BigDecimal getTotal() {
		return total;
	}

	public BigDecimal getFoodCost() {
		return foodCost;
	}

	public int getRevision() {
		return revision;
	}

	public Instant getPaidAt() {
		return paidAt;
	}

	public LocalDate getBusinessDate() {
		return businessDate;
	}

	public String getCancelReason() {
		return cancelReason;
	}

	public List<OrderLine> getLines() {
		return lines;
	}

}
