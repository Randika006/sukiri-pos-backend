package com.sukiri.pos.config;

import java.time.LocalDate;
import java.util.regex.Pattern;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** Reads the dates in addresses, such as 2026-12-24. Java also accepts years that the database cannot store. */
@Component
class BusinessDateConverter implements Converter<String, LocalDate> {

	private static final Pattern FORMAT = Pattern.compile("2\\d{3}-\\d{2}-\\d{2}");

	@Override
	public LocalDate convert(String text) {
		if (text.isBlank()) {
			return null;
		}
		if (!FORMAT.matcher(text).matches()) {
			throw new IllegalArgumentException("Use a date such as 2026-12-24.");
		}
		return LocalDate.parse(text);
	}

}
