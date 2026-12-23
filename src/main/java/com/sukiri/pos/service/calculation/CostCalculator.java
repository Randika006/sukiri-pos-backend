package com.sukiri.pos.service.calculation;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Rules for ingredient cost, food cost and margin. Plain arithmetic, with no database. */
public final class CostCalculator {

	private static final int MONEY_SCALE = 2;

	private static final int UNIT_COST_SCALE = 6;

	private static final BigDecimal HUNDRED = new BigDecimal("100");

	private CostCalculator() {
	}

	/** VAT that can be claimed back is not a cost (STK-10, STK-12). */
	public static BigDecimal deliveryCost(BigDecimal costBeforeVat, BigDecimal vatPaid, boolean vatReclaimable) {
		return vatReclaimable ? costBeforeVat : costBeforeVat.add(vatPaid);
	}

	public static BigDecimal unitCost(BigDecimal cost, BigDecimal quantity) {
		return cost.divide(quantity, UNIT_COST_SCALE, RoundingMode.HALF_UP);
	}

	/** Weighted average of the stock held and the stock received (STK-04). */
	public static BigDecimal averageUnitCost(BigDecimal quantityHeld, BigDecimal averageHeld, BigDecimal quantityReceived,
			BigDecimal costReceived) {
		return unitCost(quantityHeld.multiply(averageHeld).add(costReceived), quantityHeld.add(quantityReceived));
	}

	public static BigDecimal roundMoney(BigDecimal amount) {
		return amount.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
	}

	/** @return the margin in percent, or null when revenue is zero (CALC-09) */
	public static BigDecimal marginPercent(BigDecimal revenue, BigDecimal foodCost) {
		if (revenue.signum() == 0) {
			return null;
		}
		return revenue.subtract(foodCost).multiply(HUNDRED).divide(revenue, 2, RoundingMode.HALF_UP);
	}

}
