package com.sukiri.pos.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Reverses a paid order, and says what must be given back (VOID-10). Never edited or deleted. */
@Entity
@Immutable
public class OrderVoid {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	private Order order;

	/** The shift whose drawer gives the refund */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private CashShift shift;

	private String reason;

	private BigDecimal refundAmount;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private PaymentMethod refundMethod;

	private UUID requestKey;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Approval approval;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "voided_by")
	private User voidedBy;

	private LocalDate businessDate;

	private Instant voidedAt;

	protected OrderVoid() {
	}

	/** @param payment what is given back, in the same way as it was paid */
	public OrderVoid(Order order, Payment payment, CashShift shift, String reason, UUID requestKey, Approval approval,
			User voidedBy, Instant voidedAt) {
		this.order = order;
		this.shift = shift;
		this.reason = reason;
		this.refundAmount = payment.getAmount();
		this.refundMethod = payment.getMethod();
		this.requestKey = requestKey;
		this.approval = approval;
		this.voidedBy = voidedBy;
		this.businessDate = order.getBusinessDate();
		this.voidedAt = voidedAt;
	}

	public String getReason() {
		return reason;
	}

	public BigDecimal getRefundAmount() {
		return refundAmount;
	}

	public PaymentMethod getRefundMethod() {
		return refundMethod;
	}

	public UUID getRequestKey() {
		return requestKey;
	}

	public Approval getApproval() {
		return approval;
	}

	public User getVoidedBy() {
		return voidedBy;
	}

	public Instant getVoidedAt() {
		return voidedAt;
	}

}
