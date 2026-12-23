package com.sukiri.pos.dto.mapper;

import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.dto.response.OrderSummaryResponse;
import com.sukiri.pos.entity.Customer;
import com.sukiri.pos.entity.Discount;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderLine;
import java.math.BigDecimal;
import java.time.Instant;

public final class OrderMapper {

	private OrderMapper() {
	}

	public static OrderResponse toResponse(Order order) {
		return new OrderResponse(order.getId(), order.getOrderType(), order.getTableRef(),
				toResponse(order.getCustomer()), order.getStatus(),
				order.getLines().stream().map(OrderMapper::toResponse).toList(),
				toResponse(order.getDiscount(), order.getOrderDiscountAmount()), order.getGrossSubtotal(),
				order.getLineDiscountTotal(), order.getOrderDiscountAmount(), order.getNetSubtotal(),
				order.getServiceChargeRate(), order.getServiceCharge(), order.getVatRate(), order.getVat(),
				order.getTotal(), order.isPricesIncludeServiceCharge(), order.isPricesIncludeVat(),
				order.getCancelReason(), order.getCreatedBy().getFullName(), order.getCreatedAt());
	}

	/** @param startOfToday open orders from before this are overdue */
	public static OrderSummaryResponse toSummary(Order order, Instant startOfToday) {
		return new OrderSummaryResponse(order.getId(), order.getOrderType(), order.getTableRef(),
				order.getCustomer() == null ? null : order.getCustomer().getName(), order.getStatus(), order.getTotal(),
				order.getCreatedBy().getFullName(), order.getCreatedAt(),
				order.isOpen() && order.getCreatedAt().isBefore(startOfToday));
	}

	public static OrderResponse.Discount toResponse(Discount discount, BigDecimal amount) {
		if (discount == null) {
			return null;
		}
		return new OrderResponse.Discount(discount.getType(), discount.getValue(), amount, discount.getReason(),
				discount.getGivenBy().getFullName(),
				discount.getApproval() == null ? null : discount.getApproval().getApprovedBy().getFullName());
	}

	private static OrderResponse.Line toResponse(OrderLine line) {
		return new OrderResponse.Line(line.getId(), line.getItem().getId(), line.getItemName(), line.getUnitPrice(),
				line.getQuantity(), line.getNotes(), line.getStatus(),
				toResponse(line.getDiscount(), line.getDiscountAmount()), line.getLineTotal());
	}

	private static OrderResponse.Customer toResponse(Customer customer) {
		return customer == null ? null
				: new OrderResponse.Customer(customer.getId(), customer.getName(), customer.getPhone());
	}

}
