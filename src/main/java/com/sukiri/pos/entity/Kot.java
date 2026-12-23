package com.sukiri.pos.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A ticket for the kitchen. The id is the ticket number. Never changed once issued. */
@Entity
@Immutable
public class Kot {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Order order;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private KotType type;

	/** Null for a cancellation, which cannot be made twice for the same line */
	private UUID requestKey;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "created_by")
	private User createdBy;

	private Instant createdAt;

	@OneToMany(mappedBy = "kot", cascade = CascadeType.PERSIST)
	@OrderBy("id")
	private List<KotLine> lines = new ArrayList<>();

	protected Kot() {
	}

	public Kot(Order order, KotType type, UUID requestKey, List<OrderLine> orderLines, User createdBy,
			Instant createdAt) {
		this.order = order;
		this.type = type;
		this.requestKey = requestKey;
		this.createdBy = createdBy;
		this.createdAt = createdAt;
		orderLines.forEach(line -> lines.add(new KotLine(this, line)));
	}

	public Long getId() {
		return id;
	}

	public Order getOrder() {
		return order;
	}

	public KotType getType() {
		return type;
	}

	public User getCreatedBy() {
		return createdBy;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public List<KotLine> getLines() {
		return lines;
	}

}
