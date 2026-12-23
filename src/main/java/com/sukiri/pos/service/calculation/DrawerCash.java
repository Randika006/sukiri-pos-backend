package com.sukiri.pos.service.calculation;

import java.math.BigDecimal;

/** What went through a cash drawer in one shift. The card figures are shown with it but are not in the drawer. */
public record DrawerCash(BigDecimal openingFloat, BigDecimal cashSales, BigDecimal cashIn, BigDecimal cashOut,
		BigDecimal cashRefunds, BigDecimal cardSales, BigDecimal cardRefunds) {

	/** SHF-04 */
	public BigDecimal expected() {
		return openingFloat.add(cashSales).add(cashIn).subtract(cashOut).subtract(cashRefunds);
	}

}
