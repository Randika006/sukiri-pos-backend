package com.sukiri.pos.dto.request;

/** Tidies typed text, so that " Kottu " and "Kottu" are the same name. */
final class RequestText {

	private RequestText() {
	}

	static String trim(String text) {
		return text == null ? null : text.strip();
	}

	static String trimToNull(String text) {
		return text == null || text.isBlank() ? null : text.strip();
	}

}
