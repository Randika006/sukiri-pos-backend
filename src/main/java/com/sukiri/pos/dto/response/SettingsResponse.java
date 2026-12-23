package com.sukiri.pos.dto.response;

import java.math.BigDecimal;

/**
 * Open to all staff, because billing needs it. Rates are percentages.
 * @param cashierDiscountLimit the largest total discount a cashier can give without approval
 * @param ssclLiableShare the part of turnover that SSCL is charged on
 */
public record SettingsResponse(String businessName, String address, String phone, String receiptFooter, String tin,
		BigDecimal serviceChargeRate, boolean serviceChargeOnDineIn, boolean serviceChargeOnTakeaway,
		boolean vatRegistered, BigDecimal vatRate, boolean pricesIncludeServiceCharge, boolean pricesIncludeVat,
		BigDecimal cashierDiscountLimit, boolean ssclRegistered, BigDecimal ssclRate, BigDecimal ssclLiableShare,
		long version) {
}
