package com.sukiri.pos.exceptions;

import java.util.List;
import java.util.Map;

/** A field that is well formed but not acceptable, such as a category that does not exist. */
public class InvalidFieldException extends ApiException {

	public InvalidFieldException(String field, String message) {
		super(ErrorCode.VALIDATION_FAILED, message,
				Map.of("errors", List.of(new GlobalExceptionHandler.FieldError(field, message))));
	}

}
