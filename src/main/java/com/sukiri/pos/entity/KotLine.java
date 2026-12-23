package com.sukiri.pos.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.Immutable;

/** Copied from the order line, so that a reprint always matches the first print */
@Entity
@Immutable
public class KotLine {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private Kot kot;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private OrderLine orderLine;

	private String itemName;

	private int quantity;

	private String notes;

	protected KotLine() {
	}

	KotLine(Kot kot, OrderLine line) {
		this.kot = kot;
		this.orderLine = line;
		this.itemName = line.getItemName();
		this.quantity = line.getQuantity();
		this.notes = line.getNotes();
	}

	public String getItemName() {
		return itemName;
	}

	public int getQuantity() {
		return quantity;
	}

	public String getNotes() {
		return notes;
	}

}
