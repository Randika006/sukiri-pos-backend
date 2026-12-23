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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Cash put into or taken out of the drawer for another reason than a sale. Never edited or deleted. */
@Entity
@Immutable
public class CashMovement {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private CashShift shift;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private CashMovementType type;

	private BigDecimal amount;

	private String reason;

	private UUID requestKey;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "created_by")
	private User createdBy;

	private Instant createdAt;

	protected CashMovement() {
	}

	public CashMovement(CashShift shift, CashMovementType type, BigDecimal amount, String reason, UUID requestKey,
			User createdBy, Instant createdAt) {
		this.shift = shift;
		this.type = type;
		this.amount = amount;
		this.reason = reason;
		this.requestKey = requestKey;
		this.createdBy = createdBy;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public CashShift getShift() {
		return shift;
	}

	public CashMovementType getType() {
		return type;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public String getReason() {
		return reason;
	}

	public User getCreatedBy() {
		return createdBy;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
