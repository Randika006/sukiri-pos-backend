package com.sukiri.pos.dto.request;

/** Tidies typed text, so that " Kottu " and "Kottu" are the same name. */
final class RequestText {

	/** Far more than a drawer holds, and small enough for the totals of a shift to fit their columns */
	static final String MOST_CASH = "99999999.99";

	static final String MOST_CASH_MESSAGE = "Enter at most Rs. 99,999,999.99.";

	static final String TIN = "\\d{9}";

	static final String TIN_MESSAGE = "A TIN has exactly 9 digits.";

	/** KOTs and bills are printed in English, so only characters every receipt printer has are allowed (BILL-10). */
	static final String PRINTABLE = "[\\x20-\\x7E]*";

	static final String PRINTABLE_LINES = "[\\x20-\\x7E\\n]*";

	static final String PRINTABLE_MESSAGE = "Use English letters, numbers and common symbols only.";

	/**
	 * A name in any language that can be seen, with at least one letter or digit. Invisible characters could hide or
	 * reverse it. Only the two joiners that Sinhala and Tamil need are allowed.
	 */
	static final String NAME = "(?=.*[\\p{L}\\p{N}])"
			+ "[^\\p{Cc}\\p{Zl}\\p{Zp}\\p{Cs}\\u115F\\u1160\\u3164\\uFFA0[\\p{Cf}&&[^\\u200C\\u200D]]]*";

	static final String NAME_MESSAGE = "Use letters, numbers and common symbols only.";

	/** Text of several lines, without other control characters */
	static final String LINES = "[\\P{Cc}\\n\\t]*";

	static final String LINES_MESSAGE = "Remove the characters that cannot be shown.";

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
