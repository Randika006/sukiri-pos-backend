package com.sukiri.pos.exceptions;

import java.util.Map;

/** A failure the user can understand. The message is shown to them. */
public class ApiException extends RuntimeException {

	private final ErrorCode code;

	private final transient Map<String, Object> details;

	public ApiException(ErrorCode code, String message) {
		this(code, message, Map.of());
	}

	/** @param details extra fields for the response, such as the list of shortages */
	public ApiException(ErrorCode code, String message, Map<String, Object> details) {
		super(message);
		this.code = code;
		this.details = Map.copyOf(details);
	}

	public ErrorCode getCode() {
		return code;
	}

	public Map<String, Object> getDetails() {
		return details;
	}

}
