package com.sukiri.pos.service.calculation;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Takes the charges that menu prices include out of an amount (CALC-13). Plain arithmetic, with no database. */
public final class IncludedCharges {

	private static final int MONEY_SCALE = 2;

	private static final BigDecimal HUNDRED = new BigDecimal("100");

	private static final BigDecimal HUNDRED_SQUARED = new BigDecimal("10000");

	private IncludedCharges() {
	}

	/**
	 * VAT is charged on the service charge too, so the two rates multiply. The result is rounded once.
	 * @param serviceChargePercent the rate included in the amount, or zero
	 * @param vatPercent the rate included in the amount, or zero
	 */
	public static BigDecimal remove(BigDecimal amount, BigDecimal serviceChargePercent, BigDecimal vatPercent) {
		BigDecimal divisor = HUNDRED.add(serviceChargePercent).multiply(HUNDRED.add(vatPercent));
		return amount.multiply(HUNDRED_SQUARED).divide(divisor, MONEY_SCALE, RoundingMode.HALF_UP);
	}

}
