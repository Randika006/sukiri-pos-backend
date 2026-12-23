package com.sukiri.pos.entity;

public enum Unit {

	GRAM(" g"), MILLILITRE(" ml"), PIECE("");

	private final String suffix;

	Unit(String suffix) {
		this.suffix = suffix;
	}

	/** Text to put after a quantity in a message, such as " g" */
	public String suffix() {
		return suffix;
	}

}
