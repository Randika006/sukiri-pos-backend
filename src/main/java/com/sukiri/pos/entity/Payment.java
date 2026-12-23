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
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One payment for the whole order (PAY-01, PAY-04). Never edited or deleted. */
@Entity
@Immutable
public class Payment {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	private Order order;

	/** The shift whose drawer took it */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private CashShift shift;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private PaymentMethod method;

	private BigDecimal amount;

	/** Null for a card */
	private BigDecimal cashReceived;

	/** Null for a card */
	private BigDecimal changeGiven;

	private String cardReference;

	private UUID requestKey;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "received_by")
	private User receivedBy;

	private Instant paidAt;

	protected Payment() {
	}

	private Payment(Order order, CashShift shift, PaymentMethod method, UUID requestKey, User receivedBy) {
		this.order = order;
		this.shift = shift;
		this.method = method;
		this.amount = order.getTotal();
		this.requestKey = requestKey;
		this.receivedBy = receivedBy;
		this.paidAt = order.getPaidAt();
	}

	/** @param order must already be marked as paid */
	public static Payment inCash(Order order, CashShift shift, BigDecimal received, UUID requestKey, User receivedBy) {
		Payment payment = new Payment(order, shift, PaymentMethod.CASH, requestKey, receivedBy);
		payment.cashReceived = received;
		payment.changeGiven = received.subtract(payment.amount);
		return payment;
	}

	/** @param order must already be marked as paid */
	public static Payment byCard(Order order, CashShift shift, String reference, UUID requestKey, User receivedBy) {
		Payment payment = new Payment(order, shift, PaymentMethod.CARD, requestKey, receivedBy);
		payment.cardReference = reference;
		return payment;
	}

	public Order getOrder() {
		return order;
	}

	public PaymentMethod getMethod() {
		return method;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public BigDecimal getCashReceived() {
		return cashReceived;
	}

	public BigDecimal getChangeGiven() {
		return changeGiven;
	}

	public String getCardReference() {
		return cardReference;
	}

	public UUID getRequestKey() {
		return requestKey;
	}

	public User getReceivedBy() {
		return receivedBy;
	}

	public Instant getPaidAt() {
		return paidAt;
	}

}
