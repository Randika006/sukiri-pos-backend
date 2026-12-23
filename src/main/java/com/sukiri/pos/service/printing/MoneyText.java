package com.sukiri.pos.service.printing;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Amounts as people read them, on paper and in messages */
public final class MoneyText {

	private MoneyText() {
	}

	/** 1200 as "Rs. 1,200.00", and -390 as "-Rs. 390.00" (CALC-04) */
	public static String format(BigDecimal amount) {
		// DecimalFormat is not safe to share between threads.
		DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.ROOT));
		return (amount.signum() < 0 ? "-Rs. " : "Rs. ") + format.format(amount.abs());
	}

	/** What was counted in a drawer, compared with what should be there */
	static String difference(BigDecimal difference) {
		return switch (difference.signum()) {
			case 0 -> "Exact";
			case 1 -> format(difference) + " over";
			default -> format(difference.negate()) + " short";
		};
	}

}
