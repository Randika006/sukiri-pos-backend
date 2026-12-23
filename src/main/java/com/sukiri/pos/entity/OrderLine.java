package com.sukiri.pos.entity;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Keeps the item's name and price from when it was added (ITEM-03). */
@Entity
public class OrderLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Order order;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Item item;

	private String itemName;

	private BigDecimal unitPrice;

	private int quantity;

	private String notes;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private OrderLineStatus status = OrderLineStatus.PENDING;

	/** Null for lines sent together with a new order, which has a key of its own */
	private UUID requestKey;

	@Embedded
	private Discount discount;

	/** Zero until the totals are worked out, because Hibernate may save the line before that */
	private BigDecimal discountAmount = BigDecimal.ZERO;

	private BigDecimal lineTotal = BigDecimal.ZERO;

	/** The line's share of the order's net subtotal (DIS-09) */
	private BigDecimal netAmount = BigDecimal.ZERO;

	protected OrderLine() {
	}

	OrderLine(Order order, Item item, int quantity, String notes, UUID requestKey) {
		this.order = order;
		this.item = item;
		this.itemName = item.getName();
		this.unitPrice = item.getPrice();
		this.quantity = quantity;
		this.notes = notes;
		this.requestKey = requestKey;
	}

	void setAmounts(BigDecimal discountAmount, BigDecimal lineTotal, BigDecimal netAmount) {
		this.discountAmount = discountAmount;
		this.lineTotal = lineTotal;
		this.netAmount = netAmount;
	}

	public Long getId() {
		return id;
	}

	public Item getItem() {
		return item;
	}

	public String getItemName() {
		return itemName;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}

	public int getQuantity() {
		return quantity;
	}

	public void setQuantity(int quantity) {
		this.quantity = quantity;
	}

	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		this.notes = notes;
	}

	public OrderLineStatus getStatus() {
		return status;
	}

	public UUID getRequestKey() {
		return requestKey;
	}

	public Discount getDiscount() {
		return discount;
	}

	public void setDiscount(Discount discount) {
		this.discount = discount;
	}

	public BigDecimal getDiscountAmount() {
		return discountAmount;
	}

	public BigDecimal getLineTotal() {
		return lineTotal;
	}

	public BigDecimal getNetAmount() {
		return netAmount;
	}

}
