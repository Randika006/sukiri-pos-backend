package com.sukiri.pos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A discount on an order or on one of its lines (DIS-08) */
@Embeddable
public class Discount {

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	@Column(name = "discount_type")
	private DiscountType type;

	@Column(name = "discount_value")
	private BigDecimal value;

	@Column(name = "discount_reason")
	private String reason;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "discount_by")
	private User givenBy;

	/** Null when no approval was needed */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "discount_approval_id")
	private Approval approval;

	protected Discount() {
	}

	public Discount(DiscountType type, BigDecimal value, String reason, User givenBy) {
		this.type = type;
		this.value = value;
		this.reason = reason;
		this.givenBy = givenBy;
	}

	/** For a smaller discount that is still above the limit: it was allowed by the approval of the earlier one. */
	public void keepApprovalOf(Discount earlier) {
		approval = earlier.approval;
		if (reason == null) {
			reason = earlier.reason;
		}
	}

	public DiscountType getType() {
		return type;
	}

	public BigDecimal getValue() {
		return value;
	}

	public String getReason() {
		return reason;
	}

	public User getGivenBy() {
		return givenBy;
	}

	public Approval getApproval() {
		return approval;
	}

	public void setApproval(Approval approval) {
		this.approval = approval;
	}

}
