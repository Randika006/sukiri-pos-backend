package com.sukiri.pos.dto.request;

/** Turns every way of typing a phone number into one form, such as +94771234567. */
public final class PhoneNumber {

	/** A Sri Lankan number, or a foreign one that starts with its country code */
	static final String VALID = "\\+94[1-9]\\d{8}|\\+(?!94)[1-9]\\d{6,14}";

	static final String MESSAGE = "Enter a phone number such as 077 123 4567. Start a foreign number with + and its country code.";

	private static final String COUNTRY_CODE = "+94";

	private PhoneNumber() {
	}

	/** Text that is not a phone number is returned without its spaces, and then fails validation. */
	static String normalise(String typed) {
		if (typed == null) {
			return null;
		}
		String number = withoutSeparators(typed);
		if (number.startsWith("00")) {
			return "+" + number.substring(2);
		}
		if (number.startsWith("0")) {
			return COUNTRY_CODE + number.substring(1);
		}
		return number.matches("94\\d{9}") ? "+" + number : number;
	}

	/** The start of a stored number, from what has been typed so far. Empty when it is not a number. */
	public static String startOf(String typed) {
		String number = withoutSeparators(typed);
		return number.matches("\\+?\\d+") ? normalise(number) : "";
	}

	/** Digits from anywhere in a number, such as the last four. Empty when it is not a number. */
	public static String partOf(String typed) {
		String number = withoutSeparators(typed);
		return number.matches("\\d+") ? number : "";
	}

	private static String withoutSeparators(String typed) {
		return typed.replaceAll("[\\s().-]", "");
	}

}
