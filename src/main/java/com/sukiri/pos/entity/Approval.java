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
import java.time.Instant;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Immutable
public class Approval {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private ApprovalAction action;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "requested_by")
	private User requestedBy;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "approved_by")
	private User approvedBy;

	/** Null only for approvals made before orders existed */
	@ManyToOne(fetch = FetchType.LAZY)
	private Order order;

	private String reason;

	private Instant createdAt;

	protected Approval() {
	}

	public Approval(ApprovalAction action, Order order, User requestedBy, User approvedBy, String reason,
			Instant createdAt) {
		this.action = action;
		this.order = order;
		this.requestedBy = requestedBy;
		this.approvedBy = approvedBy;
		this.reason = reason;
		this.createdAt = createdAt;
	}

	public Long getId() {
		return id;
	}

	public ApprovalAction getAction() {
		return action;
	}

	public User getRequestedBy() {
		return requestedBy;
	}

	public User getApprovedBy() {
		return approvedBy;
	}

	public String getReason() {
		return reason;
	}

}
