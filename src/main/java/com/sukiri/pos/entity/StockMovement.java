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

/** One change in stock. Never edited or deleted; a mistake is fixed with a new adjustment. */
@Entity
@Immutable
public class StockMovement {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Ingredient ingredient;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private MovementType type;

	private BigDecimal quantityChange;

	private BigDecimal quantityAfter;

	private BigDecimal unitCost;

	@ManyToOne(fetch = FetchType.LAZY)
	private Delivery delivery;

	@ManyToOne(fetch = FetchType.LAZY)
	private Kot kot;

	private String reason;

	private UUID requestKey;

	/** Null only for changes made before logins existed */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "created_by")
	private User createdBy;

	private Instant createdAt;

	protected StockMovement() {
	}

	/** Records a change just made to the ingredient, so its quantity must already be the new one. */
	public StockMovement(Ingredient ingredient, MovementType type, BigDecimal quantityChange, BigDecimal unitCost,
			Delivery delivery, String reason, UUID requestKey, User createdBy, Instant createdAt) {
		this.ingredient = ingredient;
		this.type = type;
		this.quantityChange = quantityChange;
		this.quantityAfter = ingredient.getQuantity();
		this.unitCost = unitCost;
		this.delivery = delivery;
		this.reason = reason;
		this.requestKey = requestKey;
		this.createdBy = createdBy;
		this.createdAt = createdAt;
	}

	/** Stock used by a kitchen ticket. Its quantity must already be taken off the ingredient. */
	public static StockMovement usedBy(Kot kot, Ingredient ingredient, BigDecimal used, String description) {
		StockMovement movement = new StockMovement(ingredient, MovementType.KOT_USAGE, used.negate(),
				ingredient.getAvgUnitCost(), null, description, null, kot.getCreatedBy(), kot.getCreatedAt());
		movement.kot = kot;
		return movement;
	}

	public Long getId() {
		return id;
	}

	public Ingredient getIngredient() {
		return ingredient;
	}

	public MovementType getType() {
		return type;
	}

	public BigDecimal getQuantityChange() {
		return quantityChange;
	}

	public BigDecimal getQuantityAfter() {
		return quantityAfter;
	}

	public BigDecimal getUnitCost() {
		return unitCost;
	}

	public Delivery getDelivery() {
		return delivery;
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
