package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.request.ApprovalRequest;
import com.sukiri.pos.entity.Approval;
import com.sukiri.pos.entity.ApprovalAction;
import com.sukiri.pos.entity.Discount;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.ApprovalService;
import com.sukiri.pos.service.ApprovalService.Approver;
import com.sukiri.pos.service.SettingsService;
import com.sukiri.pos.service.calculation.OrderCalculator;
import com.sukiri.pos.service.calculation.OrderCalculator.Rates;
import com.sukiri.pos.service.calculation.OrderCalculator.Result;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Works out an order's totals again after a change, and asks for approval when its discounts become too large. */
@Component
class OrderPricing {

	/** The largest amount the columns hold */
	private static final BigDecimal MAX_MONEY = new BigDecimal("9999999999.99");

	private final SettingsService settings;

	private final ApprovalService approvals;

	OrderPricing(SettingsService settings, ApprovalService approvals) {
		this.settings = settings;
		this.approvals = approvals;
	}

	/** @return null when a cashier sent no approval. Whether one is needed is known only once the order is locked. */
	Approver checkApproval(ApprovalRequest approval, String device) {
		return approval == null && !CurrentUser.get().isAdmin() ? null : approvals.check(approval, device);
	}

	/**
	 * After a discount was set or removed. A cashier needs approval when this takes all discounts together above their
	 * limit (DIS-07), but not for making them smaller.
	 * @param earlier the discount that was replaced, if any
	 * @param changed null when it was removed
	 */
	void approveDiscount(Order order, Discount earlier, Discount changed, Approver approver) {
		BigDecimal before = discountPercent(order);
		BigDecimal limit = settings.get().cashierDiscountLimit();
		Result result = calculate(order);
		if (result.discountExceeds(limit) && result.discountExceeds(before)) {
			if (changed.getReason() == null) {
				throw new InvalidFieldException("reason", "Give a reason for a discount above " + percent(limit) + ".");
			}
			changed.setApproval(approve(order, result, approver, changed.getReason(), limit));
		}
		else if (order.getDiscountApprovedPercent() != null) {
			order.setDiscountApprovedPercent(order.getDiscountApprovedPercent().min(result.discountPercent()));
			if (earlier != null && changed != null && result.discountExceeds(limit)) {
				changed.keepApprovalOf(earlier);
			}
		}
		order.setTotals(result);
	}

	/**
	 * After lines changed. A fixed discount on a smaller order is a larger percentage, so it can go above the limit without
	 * being touched. That needs approval too, unless this much was already approved.
	 */
	void recalculate(Order order, Approver approver) {
		BigDecimal before = discountPercent(order);
		BigDecimal limit = settings.get().cashierDiscountLimit();
		BigDecimal approved = Optional.ofNullable(order.getDiscountApprovedPercent()).orElse(BigDecimal.ZERO);
		Result result = calculate(order);
		if (result.discountExceeds(limit) && result.discountExceeds(before) && result.discountExceeds(approved)) {
			approve(order, result, approver, "The order became smaller, so its discount is a larger share.", limit);
		}
		order.setTotals(result);
	}

	private Approval approve(Order order, Result result, Approver approver, String reason, BigDecimal limit) {
		if (approver == null) {
			throw new ApiException(ErrorCode.APPROVAL_REQUIRED, "The discounts would be " + percent(result.discountPercent())
					+ " of the order. An admin must approve more than " + percent(limit) + ".");
		}
		order.setDiscountApprovedPercent(result.discountPercent());
		return approvals.record(ApprovalAction.DISCOUNT, order, approver, reason);
	}

	/** 10.00 as "10%", as everywhere on screen */
	private static String percent(BigDecimal percent) {
		return percent.stripTrailingZeros().toPlainString() + "%";
	}

	/** Of the totals last saved */
	private static BigDecimal discountPercent(Order order) {
		return OrderCalculator.percentOf(order.getLineDiscountTotal().add(order.getOrderDiscountAmount()),
				order.getGrossSubtotal());
	}

	static Result calculate(Order order) {
		Result result = OrderCalculator.calculate(
				order.chargedLines()
					.stream()
					.map(line -> new OrderCalculator.Line(line.getUnitPrice(), line.getQuantity(),
							forCalculation(line.getDiscount())))
					.toList(),
				forCalculation(order.getDiscount()), new Rates(order.getServiceChargeRate(), order.getVatRate(),
						order.isPricesIncludeServiceCharge(), order.isPricesIncludeVat()));
		if (result.grossSubtotal().max(result.total()).compareTo(MAX_MONEY) > 0) {
			throw new InvalidFieldException("quantity", "The order total would be too large.");
		}
		return result;
	}

	private static OrderCalculator.Discount forCalculation(Discount discount) {
		return discount == null ? null : new OrderCalculator.Discount(discount.getType(), discount.getValue());
	}

}
