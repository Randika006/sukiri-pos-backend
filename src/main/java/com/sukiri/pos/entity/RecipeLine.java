package com.sukiri.pos.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;

/** The quantity of one ingredient used to make one unit of an item */
@Entity
public class RecipeLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Item item;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Ingredient ingredient;

	private BigDecimal quantity;

	protected RecipeLine() {
	}

	public RecipeLine(Item item, Ingredient ingredient, BigDecimal quantity) {
		this.item = item;
		this.ingredient = ingredient;
		this.quantity = quantity;
	}

	public Ingredient getIngredient() {
		return ingredient;
	}

	public BigDecimal getQuantity() {
		return quantity;
	}

	public void setQuantity(BigDecimal quantity) {
		this.quantity = quantity;
	}

}
