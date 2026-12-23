package com.sukiri.pos.exceptions;

import org.springframework.http.HttpStatus;

/** Stable codes the frontend acts on. Each feature adds its own. */
public enum ErrorCode {

	VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
	NOT_FOUND(HttpStatus.NOT_FOUND),
	REQUEST_NOT_SUPPORTED(HttpStatus.METHOD_NOT_ALLOWED),
	STALE_DATA(HttpStatus.CONFLICT),
	CONCURRENT_UPDATE(HttpStatus.CONFLICT),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR);

	private final HttpStatus status;

	ErrorCode(HttpStatus status) {
		this.status = status;
	}

	public HttpStatus status() {
		return status;
	}

}
