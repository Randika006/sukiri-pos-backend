package com.sukiri.pos.service.calculation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class CostCalculatorTests {

	@Test
	void averagesCostAsInTheSpecExample() {
		// 10 kg at Rs. 300.00 per kg plus 5 kg at Rs. 360.00 per kg gives Rs. 320.00 per kg (STK-04)
		assertThat(CostCalculator.averageUnitCost(new BigDecimal("10000"), new BigDecimal("0.3"),
				new BigDecimal("5000"), new BigDecimal("1800")))
			.isEqualTo("0.320000");
	}

	@Test
	void firstDeliverySetsTheAverage() {
		assertThat(CostCalculator.averageUnitCost(BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("3"),
				new BigDecimal("100")))
			.isEqualTo("33.333333");
	}

	@Test
	void onlyVatThatCannotBeReclaimedIsACost() {
		BigDecimal cost = new BigDecimal("10000.00");
		BigDecimal vat = new BigDecimal("1800.00");

		assertThat(CostCalculator.deliveryCost(cost, vat, true)).isEqualByComparingTo("10000.00");
		assertThat(CostCalculator.deliveryCost(cost, vat, false)).isEqualByComparingTo("11800.00");
	}

	@Test
	void calculatesMarginAsInTheSpecExample() {
		assertThat(CostCalculator.marginPercent(new BigDecimal("3510.00"), new BigDecimal("1500.00")))
			.isEqualTo("57.26");
	}

	@Test
	void marginCanBeNegativeOrAbsent() {
		assertThat(CostCalculator.marginPercent(new BigDecimal("100"), new BigDecimal("150"))).isEqualTo("-50.00");
		assertThat(CostCalculator.marginPercent(new BigDecimal("0.00"), new BigDecimal("150"))).isNull();
	}

}
