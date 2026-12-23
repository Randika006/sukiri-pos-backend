package com.sukiri.pos.dto.response;

import com.sukiri.pos.entity.DiscountType;
import com.sukiri.pos.entity.OrderLineStatus;
import com.sukiri.pos.entity.OrderStatus;
import com.sukiri.pos.entity.OrderType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Open to all staff, so it never holds food cost or profit.
 * @param id also the order number
 * @param customer null for a walk-in
 * @param serviceChargeRate zero when this order has no service charge
 * @param vatRate zero when this order has no VAT
 * @param discount null when the order as a whole has none
 */
public record OrderResponse(Long id, OrderType orderType, String tableRef, Customer customer, OrderStatus status,
		List<Line> lines, Discount discount, BigDecimal grossSubtotal, BigDecimal lineDiscountTotal,
		BigDecimal orderDiscountAmount, BigDecimal netSubtotal, BigDecimal serviceChargeRate, BigDecimal serviceCharge,
		BigDecimal vatRate, BigDecimal vat, BigDecimal total, boolean pricesIncludeServiceCharge,
		boolean pricesIncludeVat, String cancelReason, String createdBy, Instant createdAt) {

	public record Customer(Long id, String name, String phone) {
	}

	/** @param discount null when the line has none */
	public record Line(Long id, Long itemId, String itemName, BigDecimal unitPrice, int quantity, String notes,
			OrderLineStatus status, Discount discount, BigDecimal lineTotal) {
	}

	/** @param approvedBy null when no approval was needed */
	public record Discount(DiscountType type, BigDecimal value, BigDecimal amount, String reason, String givenBy,
			String approvedBy) {
	}

}
