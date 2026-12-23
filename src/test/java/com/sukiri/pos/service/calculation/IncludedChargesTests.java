package com.sukiri.pos.service.calculation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class IncludedChargesTests {

	/** The second row is the example in spec section 9.5. */
	@ParameterizedTest
	@CsvSource({ "3510.00, 0, 0, 3510.00", "3510.00, 10.00, 18.00, 2704.16", "3510.00, 0, 18.00, 2974.58",
			"3510.00, 10.00, 0, 3190.91", "0.00, 10.00, 18.00, 0.00" })
	void removesChargesInOneStep(BigDecimal amount, BigDecimal serviceCharge, BigDecimal vat, String expected) {
		assertThat(IncludedCharges.remove(amount, serviceCharge, vat)).isEqualTo(expected);
	}

}
