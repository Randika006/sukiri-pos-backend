package com.sukiri.pos.service.printing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyTextTests {

	@ParameterizedTest
	@CsvSource(delimiter = '|', textBlock = """
			0             | Rs. 0.00
			1200.00       | Rs. 1,200.00
			-390          | -Rs. 390.00
			9999999999.99 | Rs. 9,999,999,999.99""")
	void showsRupees(BigDecimal amount, String expected) {
		assertThat(MoneyText.format(amount)).isEqualTo(expected);
	}

}
