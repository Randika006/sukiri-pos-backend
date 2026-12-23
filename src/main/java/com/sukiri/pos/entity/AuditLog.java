package com.sukiri.pos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.time.Instant;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Who changed what, with the record as JSON before and after. Never edited or deleted (NFR-04). */
@Entity
@Immutable
public class AuditLog {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private User user;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private AuditAction action;

	private String entityType;

	private Long entityId;

	@Column(columnDefinition = "text")
	private String beforeValue;

	@Column(columnDefinition = "text")
	private String afterValue;

	private Instant createdAt;

	protected AuditLog() {
	}

	public AuditLog(User user, AuditAction action, Long entityId, String beforeValue, String afterValue,
			Instant createdAt) {
		this.user = user;
		this.action = action;
		this.entityType = action.entityType();
		this.entityId = entityId;
		this.beforeValue = beforeValue;
		this.afterValue = afterValue;
		this.createdAt = createdAt;
	}

}
