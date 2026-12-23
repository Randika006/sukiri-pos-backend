package com.sukiri.pos.exceptions;

import com.sukiri.pos.entity.Unit;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class InsufficientStockException extends ApiException {

	/** @param items menu items that need the ingredient; empty when stock was changed directly */
	public record Shortage(String ingredient, Unit unit, BigDecimal available, BigDecimal needed, List<String> items) {

		String describe() {
			return "%s: %s left, %s needed".formatted(ingredient, amount(available), amount(needed));
		}

		private String amount(BigDecimal quantity) {
			// 25000.000 as "25,000 g". DecimalFormat is not safe to share between threads.
			return new DecimalFormat("#,##0.###", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(quantity)
					+ unit.suffix();
		}

	}

	public InsufficientStockException(List<Shortage> shortages) {
		super(ErrorCode.INSUFFICIENT_STOCK,
				"Not enough stock. " + String.join("; ", shortages.stream().map(Shortage::describe).toList()) + ".",
				Map.of("shortages", shortages));
	}

}
