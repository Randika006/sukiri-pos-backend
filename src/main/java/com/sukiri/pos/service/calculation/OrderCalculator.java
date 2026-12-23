package com.sukiri.pos.service.calculation;

import com.sukiri.pos.entity.DiscountType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** The only place that works out what an order costs (spec section 9). Plain arithmetic, with no database. */
public final class OrderCalculator {

	private static final BigDecimal HUNDRED = new BigDecimal("100");

	private static final BigDecimal HALF_CENT = new BigDecimal("0.005");

	private static final BigDecimal ZERO = new BigDecimal("0.00");

	private OrderCalculator() {
	}

	public record Discount(DiscountType type, BigDecimal value) {
	}

	/** @param discount null for none */
	public record Line(BigDecimal unitPrice, int quantity, Discount discount) {
	}

	/** Percentages. A charge that does not apply to the order has a rate of zero. */
	public record Rates(BigDecimal serviceCharge, BigDecimal vat, boolean pricesIncludeServiceCharge,
			boolean pricesIncludeVat) {
	}

	/** @param net the line's share of the net subtotal (DIS-09) */
	public record LineResult(BigDecimal discount, BigDecimal total, BigDecimal net) {
	}

	/** @param grossSales the gross subtotal without charges that prices include, for reports (REP-06) */
	public record Result(List<LineResult> lines, BigDecimal grossSubtotal, BigDecimal lineDiscounts,
			BigDecimal orderDiscount, BigDecimal discountedSubtotal, BigDecimal netSubtotal, BigDecimal serviceCharge,
			BigDecimal vat, BigDecimal total, BigDecimal grossSales, int discountCount) {

		/** All discounts as a percentage of the gross subtotal, rounded up */
		public BigDecimal discountPercent() {
			return percentOf(lineDiscounts.add(orderDiscount), grossSubtotal);
		}

		/**
		 * Whether all discounts together are above a percentage (DIS-07). Each discount is rounded to the cent, so half a
		 * cent for each is not counted. Without this, a discount of exactly the limit could be refused.
		 */
		public boolean discountExceeds(BigDecimal percent) {
			BigDecimal allowed = grossSubtotal.multiply(percent)
				.divide(HUNDRED)
				.add(HALF_CENT.multiply(BigDecimal.valueOf(discountCount)));
			return lineDiscounts.add(orderDiscount).compareTo(allowed) > 0;
		}

	}

	/** @param orderDiscount null for none */
	public static Result calculate(List<Line> lines, Discount orderDiscount, Rates rates) {
		BigDecimal gross = ZERO;
		BigDecimal lineDiscounts = ZERO;
		BigDecimal sumOfLines = ZERO;
		int discountCount = orderDiscount == null ? 0 : 1;
		List<BigDecimal> discounts = new ArrayList<>();
		List<BigDecimal> totals = new ArrayList<>();
		for (Line line : lines) {
			BigDecimal lineGross = grossOf(line.unitPrice(), line.quantity());
			BigDecimal discount = amountOf(line.discount(), lineGross);
			discountCount += line.discount() == null ? 0 : 1;
			gross = gross.add(lineGross);
			lineDiscounts = lineDiscounts.add(discount);
			sumOfLines = sumOfLines.add(lineGross.subtract(discount));
			discounts.add(discount);
			totals.add(lineGross.subtract(discount));
		}

		BigDecimal discountOnOrder = amountOf(orderDiscount, sumOfLines);
		BigDecimal discounted = sumOfLines.subtract(discountOnOrder);
		BigDecimal net = withoutIncluded(discounted, rates);
		BigDecimal serviceCharge = percentage(net, rates.serviceCharge());
		BigDecimal vat;
		boolean hasVat = rates.vat().signum() > 0;
		boolean allIncluded = (rates.pricesIncludeServiceCharge() || rates.serviceCharge().signum() == 0)
				&& (rates.pricesIncludeVat() || !hasVat);
		if (allIncluded && hasVat) {
			// Rounding must not change the price on the menu (CALC-15).
			vat = discounted.subtract(net).subtract(serviceCharge);
		}
		else {
			if (rates.pricesIncludeServiceCharge()) {
				serviceCharge = discounted.subtract(net);
			}
			vat = percentage(net.add(serviceCharge), rates.vat());
		}

		List<BigDecimal> shares = share(net, totals, sumOfLines);
		List<LineResult> results = new ArrayList<>();
		for (int i = 0; i < totals.size(); i++) {
			results.add(new LineResult(discounts.get(i), totals.get(i), shares.get(i)));
		}
		return new Result(List.copyOf(results), gross, lineDiscounts, discountOnOrder, discounted, net, serviceCharge,
				vat, net.add(serviceCharge).add(vat), withoutIncluded(gross, rates), discountCount);
	}

	public static BigDecimal grossOf(BigDecimal unitPrice, int quantity) {
		return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
	}

	/** @return the percentage rounded up, or zero when there is nothing to take a percentage of */
	public static BigDecimal percentOf(BigDecimal part, BigDecimal whole) {
		return whole.signum() == 0 ? ZERO : part.multiply(HUNDRED).divide(whole, 2, RoundingMode.UP);
	}

	/** A fixed discount is never more than the amount it applies to, which may have become smaller since. */
	private static BigDecimal amountOf(Discount discount, BigDecimal appliesTo) {
		if (discount == null) {
			return ZERO;
		}
		return switch (discount.type()) {
			case PERCENT -> percentage(appliesTo, discount.value());
			case AMOUNT -> CostCalculator.roundMoney(discount.value().min(appliesTo));
		};
	}

	private static BigDecimal percentage(BigDecimal amount, BigDecimal percent) {
		return amount.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
	}

	private static BigDecimal withoutIncluded(BigDecimal amount, Rates rates) {
		return IncludedCharges.remove(amount, rates.pricesIncludeServiceCharge() ? rates.serviceCharge() : BigDecimal.ZERO,
				rates.pricesIncludeVat() ? rates.vat() : BigDecimal.ZERO);
	}

	/** Splits the net subtotal by line total. The largest line takes the rounding difference, so it adds up exactly. */
	private static List<BigDecimal> share(BigDecimal net, List<BigDecimal> totals, BigDecimal sum) {
		List<BigDecimal> shares = new ArrayList<>();
		BigDecimal left = net;
		int largest = 0;
		for (int i = 0; i < totals.size(); i++) {
			BigDecimal share = sum.signum() == 0 ? ZERO
					: net.multiply(totals.get(i)).divide(sum, 2, RoundingMode.HALF_UP);
			shares.add(share);
			left = left.subtract(share);
			if (totals.get(i).compareTo(totals.get(largest)) > 0) {
				largest = i;
			}
		}
		if (!shares.isEmpty()) {
			shares.set(largest, shares.get(largest).add(left));
		}
		return shares;
	}

}
