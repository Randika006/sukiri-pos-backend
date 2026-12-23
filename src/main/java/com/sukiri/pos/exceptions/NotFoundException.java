package com.sukiri.pos.exceptions;

public class NotFoundException extends ApiException {

	public NotFoundException(String what) {
		super(ErrorCode.NOT_FOUND, what + " was not found.");
	}

}
