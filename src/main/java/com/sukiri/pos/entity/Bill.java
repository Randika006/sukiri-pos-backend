package com.sukiri.pos.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import java.time.Instant;

/** Keeps one number for an order, however often it is printed (BILL-06). */
@Entity
public class Bill {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	private Order order;

	private long billNumber;

	/** The state of the order that was last printed, or null when it was not printed yet */
	private Integer printedRevision;

	/** When it was first printed as paid. Every later print is a copy (BILL-07). */
	private Instant paidPrintedAt;

	private Instant createdAt;

	protected Bill() {
	}

	public Bill(Order order, long billNumber, Instant createdAt) {
		this.order = order;
		this.billNumber = billNumber;
		this.createdAt = createdAt;
	}

	/** True when the order changed since the bill was last printed */
	public boolean isOutdated() {
		return printedRevision != null && printedRevision != order.getRevision();
	}

	public void printed(Instant at) {
		printedRevision = order.getRevision();
		if (paidPrintedAt == null && order.getStatus() == OrderStatus.PAID) {
			paidPrintedAt = at;
		}
	}

	public Order getOrder() {
		return order;
	}

	public long getBillNumber() {
		return billNumber;
	}

	public Instant getPaidPrintedAt() {
		return paidPrintedAt;
	}

}
