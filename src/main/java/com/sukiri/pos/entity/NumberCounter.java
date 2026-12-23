package com.sukiri.pos.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

/** Gives out numbers without gaps. Lock it before taking one. */
@Entity
public class NumberCounter {

	public static final String BILL = "BILL";

	public static final String TAX_INVOICE = "TAX_INVOICE";

	@Id
	private String name;

	private long nextValue;

	protected NumberCounter() {
	}

	public long take() {
		return nextValue++;
	}

}
