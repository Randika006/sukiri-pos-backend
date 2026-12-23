package com.sukiri.pos.exceptions;

import org.springframework.http.HttpStatus;

/** Stable codes the frontend acts on. Each feature adds its own. */
public enum ErrorCode {

	VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
	NOT_AUTHENTICATED(HttpStatus.UNAUTHORIZED),
	BAD_CREDENTIALS(HttpStatus.UNAUTHORIZED),
	FORBIDDEN(HttpStatus.FORBIDDEN),
	PASSWORD_CHANGE_REQUIRED(HttpStatus.FORBIDDEN),
	APPROVAL_REQUIRED(HttpStatus.FORBIDDEN),
	APPROVAL_REJECTED(HttpStatus.FORBIDDEN),
	NOT_FOUND(HttpStatus.NOT_FOUND),
	REQUEST_NOT_SUPPORTED(HttpStatus.METHOD_NOT_ALLOWED),
	DUPLICATE_NAME(HttpStatus.CONFLICT),
	DUPLICATE_PHONE(HttpStatus.CONFLICT),
	CATEGORY_IN_USE(HttpStatus.CONFLICT),
	INGREDIENT_IN_USE(HttpStatus.CONFLICT),
	UNIT_LOCKED(HttpStatus.CONFLICT),
	LAST_ADMIN(HttpStatus.CONFLICT),
	INSUFFICIENT_STOCK(HttpStatus.CONFLICT),
	INVALID_ORDER_STATUS(HttpStatus.CONFLICT),
	PENDING_LINES(HttpStatus.CONFLICT),
	TOTAL_CHANGED(HttpStatus.CONFLICT),
	NO_OPEN_SHIFT(HttpStatus.CONFLICT),
	VOID_WINDOW_CLOSED(HttpStatus.CONFLICT),
	NOT_ENOUGH_CASH(HttpStatus.CONFLICT),
	NOTHING_TO_SEND(HttpStatus.CONFLICT),
	ITEM_NOT_SELLABLE(HttpStatus.CONFLICT),
	SHIFT_ALREADY_OPEN(HttpStatus.CONFLICT),
	SHIFT_NOT_OPEN(HttpStatus.CONFLICT),
	STALE_DATA(HttpStatus.CONFLICT),
	CONCURRENT_UPDATE(HttpStatus.CONFLICT),
	TOO_MANY_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

	private final HttpStatus status;

	ErrorCode(HttpStatus status) {
		this.status = status;
	}

	public HttpStatus status() {
		return status;
	}

}
