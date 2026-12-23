package com.sukiri.pos.service.calculation;

import static org.assertj.core.api.Assertions.assertThat;

import com.sukiri.pos.entity.DiscountType;
import com.sukiri.pos.service.calculation.OrderCalculator.Discount;
import com.sukiri.pos.service.calculation.OrderCalculator.Line;
import com.sukiri.pos.service.calculation.OrderCalculator.LineResult;
import com.sukiri.pos.service.calculation.OrderCalculator.Rates;
import com.sukiri.pos.service.calculation.OrderCalculator.Result;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OrderCalculatorTests {

	private static final Rates ADDED = rates("10", "18", false, false);

	/** Two Chicken Kottu and a Seafood Fried Rice, as in spec section 9.4 */
	private static final List<Line> SPEC_LINES = List.of(line("1200.00", 2, null), line("1500.00", 1, null));

	private static Rates rates(String serviceCharge, String vat, boolean includeServiceCharge, boolean includeVat) {
		return new Rates(new BigDecimal(serviceCharge), new BigDecimal(vat), includeServiceCharge, includeVat);
	}

	private static Line line(String price, int quantity, Discount discount) {
		return new Line(new BigDecimal(price), quantity, discount);
	}

	private static Discount percent(String value) {
		return new Discount(DiscountType.PERCENT, new BigDecimal(value));
	}

	private static Discount amount(String value) {
		return new Discount(DiscountType.AMOUNT, new BigDecimal(value));
	}

	private static BigDecimal sumOfNet(Result result) {
		return result.lines().stream().map(LineResult::net).reduce(BigDecimal.ZERO, BigDecimal::add);
	}

	@Test
	void matchesTheExampleInSection94() {
		Result result = OrderCalculator.calculate(SPEC_LINES, percent("10"), ADDED);

		assertThat(result.grossSubtotal()).isEqualTo("3900.00");
		assertThat(result.orderDiscount()).isEqualTo("390.00");
		assertThat(result.netSubtotal()).isEqualTo("3510.00");
		assertThat(result.serviceCharge()).isEqualTo("351.00");
		assertThat(result.vat()).isEqualTo("694.98");
		assertThat(result.total()).isEqualTo("4555.98");
		assertThat(CostCalculator.marginPercent(result.netSubtotal(), new BigDecimal("1500.00"))).isEqualTo("57.26");
	}

	@Test
	void matchesTheExampleInSection95() {
		Result result = OrderCalculator.calculate(SPEC_LINES, percent("10"), rates("10", "18", true, true));

		assertThat(result.discountedSubtotal()).isEqualTo("3510.00");
		assertThat(result.netSubtotal()).isEqualTo("2704.16");
		assertThat(result.serviceCharge()).isEqualTo("270.42");
		assertThat(result.vat()).isEqualTo("535.42");
		assertThat(result.total()).isEqualTo("3510.00");
	}

	@ParameterizedTest
	@CsvSource({
			// Takeaway: no service charge, and VAT on the food alone
			"0, 18, false, false, 1000.00, 0.00, 180.00, 1180.00",
			// Not VAT-registered
			"10, 0, false, false, 1000.00, 100.00, 0.00, 1100.00",
			// Only VAT is in the price
			"10, 18, false, true, 847.46, 84.75, 167.80, 1100.01",
			// Only the service charge is in the price
			"10, 18, true, false, 909.09, 90.91, 180.00, 1180.00",
			// The price includes a service charge that this order type does not have
			"0, 18, true, true, 847.46, 0.00, 152.54, 1000.00", "10, 0, true, true, 909.09, 90.91, 0.00, 1000.00" })
	void addsOrTakesOutEachCharge(String serviceChargeRate, String vatRate, boolean includeServiceCharge,
			boolean includeVat, String net, String serviceCharge, String vat, String total) {
		Result result = OrderCalculator.calculate(List.of(line("1000.00", 1, null)), null,
				rates(serviceChargeRate, vatRate, includeServiceCharge, includeVat));

		assertThat(result.netSubtotal()).isEqualTo(net);
		assertThat(result.serviceCharge()).isEqualTo(serviceCharge);
		assertThat(result.vat()).isEqualTo(vat);
		assertThat(result.total()).isEqualTo(total);
	}

	@Test
	void takesLineDiscountsFirst() {
		Result result = OrderCalculator.calculate(
				List.of(line("1200.00", 2, percent("50")), line("1500.00", 1, amount("300"))), percent("10"), ADDED);

		assertThat(result.lines()).extracting(LineResult::discount)
			.containsExactly(new BigDecimal("1200.00"), new BigDecimal("300.00"));
		assertThat(result.lineDiscounts()).isEqualTo("1500.00");
		assertThat(result.orderDiscount()).isEqualTo("240.00");
		assertThat(result.netSubtotal()).isEqualTo("2160.00");
		assertThat(result.discountPercent()).isEqualTo("44.62");
	}

	@Test
	void aFixedDiscountIsNeverMoreThanTheOrder() {
		Result result = OrderCalculator.calculate(List.of(line("100.00", 1, amount("150"))), amount("500"), ADDED);

		assertThat(result.lineDiscounts()).isEqualTo("100.00");
		assertThat(result.orderDiscount()).isEqualTo("0.00");
		assertThat(result.total()).isEqualTo("0.00");
	}

	@Test
	void anEmptyOrderCostsNothing() {
		Result result = OrderCalculator.calculate(List.of(), percent("10"), ADDED);

		assertThat(result.total()).isEqualTo("0.00");
		assertThat(result.discountPercent()).isEqualTo("0.00");
		assertThat(result.discountExceeds(BigDecimal.ZERO)).isFalse();
	}

	@Test
	void theLargestLineTakesTheRoundingDifference() {
		Result result = OrderCalculator.calculate(
				List.of(line("100.00", 1, null), line("100.00", 1, null), line("100.00", 1, null)), amount("200"), ADDED);

		assertThat(result.lines()).extracting(LineResult::net)
			.containsExactly(new BigDecimal("33.34"), new BigDecimal("33.33"), new BigDecimal("33.33"));
	}

	@Test
	void aDiscountOfExactlyTheLimitIsNotAboveIt() {
		BigDecimal limit = new BigDecimal("10.00");
		// 10% is 123.455, which rounds up to 123.46.
		assertThat(OrderCalculator.calculate(List.of(line("1234.55", 1, null)), percent("10"), ADDED)
			.discountExceeds(limit)).isFalse();
		assertThat(OrderCalculator.calculate(List.of(line("1234.55", 1, null)), percent("10.01"), ADDED)
			.discountExceeds(limit)).isTrue();
		assertThat(OrderCalculator
			.calculate(List.of(line("1000.00", 1, percent("6")), line("1000.00", 1, percent("6"))), percent("5"), ADDED)
			.discountExceeds(limit)).isTrue();
	}

	/** Random orders under every setting. The seed is fixed, so a failure can be repeated. */
	@Test
	void theFiguresAlwaysAddUp() {
		Random random = new Random(2026);
		for (int run = 0; run < 20_000; run++) {
			List<Line> lines = new ArrayList<>();
			for (int i = random.nextInt(6); i >= 0; i--) {
				lines.add(new Line(BigDecimal.valueOf(1 + random.nextInt(500_000), 2), 1 + random.nextInt(9),
						random.nextInt(3) == 0 ? randomDiscount(random) : null));
			}
			Rates rates = rates(random.nextBoolean() ? "10" : "0", random.nextBoolean() ? "18" : "0",
					random.nextBoolean(), random.nextBoolean());
			Result result = OrderCalculator.calculate(lines, random.nextBoolean() ? randomDiscount(random) : null, rates);

			String order = lines + " " + rates;
			assertThat(sumOfNet(result)).as(order).isEqualTo(result.netSubtotal());
			assertThat(result.total()).as(order)
				.isEqualTo(result.netSubtotal().add(result.serviceCharge()).add(result.vat()))
				.isGreaterThanOrEqualTo(BigDecimal.ZERO);
			assertThat(result.serviceCharge()).as(order).isGreaterThanOrEqualTo(BigDecimal.ZERO);
			assertThat(result.vat()).as(order).isGreaterThanOrEqualTo(BigDecimal.ZERO);
			assertThat(result.grossSales()).as(order).isGreaterThanOrEqualTo(result.netSubtotal());
			boolean serviceChargeInPrice = rates.pricesIncludeServiceCharge() || rates.serviceCharge().signum() == 0;
			boolean vatInPrice = rates.pricesIncludeVat() || rates.vat().signum() == 0;
			if (serviceChargeInPrice && vatInPrice) {
				assertThat(result.total()).as(order).isEqualTo(result.discountedSubtotal());
			}
		}
	}

	private static Discount randomDiscount(Random random) {
		return random.nextBoolean() ? new Discount(DiscountType.PERCENT, BigDecimal.valueOf(1 + random.nextInt(10_000), 2))
				: new Discount(DiscountType.AMOUNT, BigDecimal.valueOf(1 + random.nextInt(300_000), 2));
	}

}
