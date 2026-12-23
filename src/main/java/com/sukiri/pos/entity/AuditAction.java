package com.sukiri.pos.entity;

public enum AuditAction {

	USER_CREATED("USER"), USER_UPDATED("USER"), PASSWORD_CHANGED("USER"), PASSWORD_RESET("USER"),
	ITEM_CREATED("ITEM"), ITEM_UPDATED("ITEM"), RECIPE_UPDATED("ITEM"),
	SETTINGS_UPDATED("SETTINGS"),
	DISCOUNT_CHANGED("ORDER"), LINE_CANCELLED("ORDER"), ORDER_CANCELLED("ORDER"),
	ORDER_VOIDED("ORDER");

	private final String entityType;

	AuditAction(String entityType) {
		this.entityType = entityType;
	}

	public String entityType() {
		return entityType;
	}

}
