package com.sukiri.pos.dto.request;

/** Tidies typed text, so that " Kottu " and "Kottu" are the same name. */
final class RequestText {

	static final String TIN = "\\d{9}";

	static final String TIN_MESSAGE = "A TIN has exactly 9 digits.";

	private RequestText() {
	}

	static String trim(String text) {
		return text == null ? null : text.strip();
	}

	/** Text of several lines, with the same line ending on every system */
	static String lines(String text) {
		return trimToNull(text == null ? null : text.replace("\r\n", "\n"));
	}

	static String trimToNull(String text) {
		return text == null || text.isBlank() ? null : text.strip();
	}

}
