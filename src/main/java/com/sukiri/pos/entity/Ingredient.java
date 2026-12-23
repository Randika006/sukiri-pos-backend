package com.sukiri.pos.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OptimisticLock;
import org.hibernate.type.SqlTypes;

/**
 * Quantity and average cost change with every sale and delivery, always under a row lock. They do not raise the
 * version, so selling food never blocks an admin who is editing the ingredient. In return, every change to an
 * ingredient must load it with the row lock.
 */
@Entity
public class Ingredient extends EditableEntity {

	private String name;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private Unit unit;

	@OptimisticLock(excluded = true)
	private BigDecimal quantity = new BigDecimal("0.000");

	private BigDecimal lowStockLevel;

	@OptimisticLock(excluded = true)
	private BigDecimal avgUnitCost = new BigDecimal("0.000000");

	private boolean active = true;

	public boolean isLow() {
		return quantity.compareTo(lowStockLevel) <= 0;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public Unit getUnit() {
		return unit;
	}

	public void setUnit(Unit unit) {
		this.unit = unit;
	}

	public BigDecimal getQuantity() {
		return quantity;
	}

	public void setQuantity(BigDecimal quantity) {
		this.quantity = quantity;
	}

	public BigDecimal getLowStockLevel() {
		return lowStockLevel;
	}

	public void setLowStockLevel(BigDecimal lowStockLevel) {
		this.lowStockLevel = lowStockLevel;
	}

	public BigDecimal getAvgUnitCost() {
		return avgUnitCost;
	}

	public void setAvgUnitCost(BigDecimal avgUnitCost) {
		this.avgUnitCost = avgUnitCost;
	}

	public boolean isActive() {
		return active;
	}

	public void setActive(boolean active) {
		this.active = active;
	}

}
