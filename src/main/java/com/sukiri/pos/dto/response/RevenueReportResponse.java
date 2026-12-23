package com.sukiri.pos.dto.response;

import com.sukiri.pos.service.calculation.ReportPeriod;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * @param toDate whether the period is still in progress (REP-11)
 * @param breakdown by hour for a day, otherwise by day
 * @param items best sellers first
 * @param sscl null when the business is not registered for it
 */
public record RevenueReportResponse(ReportPeriod period, LocalDate from, LocalDate to, boolean toDate, Sales sales,
		Collected collected, List<Slice> breakdown, List<ItemSales> items, Losses losses, VatGuide vat, SsclGuide sscl) {

	/**
	 * Service charge and VAT are in none of these (CALC-02).
	 * @param averageRevenue for each order, or null without orders
	 * @param marginPercent null when revenue is zero (CALC-09)
	 */
	public record Sales(long orders, BigDecimal grossSales, BigDecimal discounts, BigDecimal revenue,
			BigDecimal averageRevenue, BigDecimal foodCost, BigDecimal grossProfit, BigDecimal marginPercent) {
	}

	/** What customers paid. The total is also the revenue, service charge and VAT together. */
	public record Collected(BigDecimal serviceCharge, BigDecimal vat, BigDecimal cash, BigDecimal card,
			BigDecimal total) {
	}

	/** @param hour 0 to 23, or null when the slice is a whole day */
	public record Slice(LocalDate date, Integer hour, long orders, BigDecimal revenue, BigDecimal foodCost,
			BigDecimal grossProfit, BigDecimal marginPercent) {
	}

	public record ItemSales(Long itemId, String name, long quantity, BigDecimal revenue, BigDecimal foodCost,
			BigDecimal grossProfit, BigDecimal marginPercent) {
	}

	/** Not taken off the gross profit (REP-07) */
	public record Losses(long voidedOrders, BigDecimal voidedValue, BigDecimal voidedFoodCost, long cancelledLines,
			BigDecimal cancelledFoodCost, BigDecimal totalFoodCost) {
	}

	/** @param difference below zero when more can be claimed back than was collected */
	public record VatGuide(BigDecimal collected, BigDecimal reclaimable, BigDecimal difference) {
	}

	public record SsclGuide(BigDecimal turnover, BigDecimal liableShare, BigDecimal rate, BigDecimal estimate) {
	}

}
