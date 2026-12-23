package com.sukiri.pos.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
public class Delivery {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Ingredient ingredient;

	private BigDecimal quantity;

	private BigDecimal costBeforeVat;

	private BigDecimal vatPaid;

	private boolean vatReclaimable;

	private LocalDate businessDate;

	private Instant createdAt;

	protected Delivery() {
	}

	public Delivery(Ingredient ingredient, BigDecimal quantity, BigDecimal costBeforeVat, BigDecimal vatPaid,
			boolean vatReclaimable, LocalDate businessDate, Instant createdAt) {
		this.ingredient = ingredient;
		this.quantity = quantity;
		this.costBeforeVat = costBeforeVat;
		this.vatPaid = vatPaid;
		this.vatReclaimable = vatReclaimable;
		this.businessDate = businessDate;
		this.createdAt = createdAt;
	}

	public BigDecimal getCostBeforeVat() {
		return costBeforeVat;
	}

	public BigDecimal getVatPaid() {
		return vatPaid;
	}

	public boolean isVatReclaimable() {
		return vatReclaimable;
	}

}
