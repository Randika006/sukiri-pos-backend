package com.sukiri.pos.dto.request;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneNumberTests {

	@ParameterizedTest
	@CsvSource({ "0771234567, +94771234567", "' 077-123 4567 ', +94771234567", "+94 77 123 4567, +94771234567",
			"94771234567, +94771234567", "0094771234567, +94771234567", "(011) 234 5678, +94112345678",
			"+44 20 7946 0958, +442079460958" })
	void storesOneForm(String typed, String expected) {
		assertThat(PhoneNumber.normalise(typed)).isEqualTo(expected).matches(PhoneNumber.VALID);
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "12345", "077123456", "07712345678", "+94 077 123 4567", "+1", "call me", "077123456x" })
	void otherTextIsNotValid(String typed) {
		assertThat(PhoneNumber.normalise(typed)).doesNotMatch(PhoneNumber.VALID);
	}

	@Test
	void searchesByStartOrPart() {
		assertThat(PhoneNumber.startOf("077 12")).isEqualTo("+947712");
		assertThat(PhoneNumber.partOf("45 67")).isEqualTo("4567");
		assertThat(PhoneNumber.startOf("Nimal")).isEmpty();
		assertThat(PhoneNumber.partOf("Nimal")).isEmpty();
	}

}
