package com.sukiri.pos.service.impl;

import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.OrderLine;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.repo.OrderRepository;
import org.springframework.stereotype.Component;

/** Locks an order before anything about it is checked. Must be the first read of the order in the transaction. */
@Component
class LockedOrders {

	private final OrderRepository orders;

	LockedOrders(OrderRepository orders) {
		this.orders = orders;
	}

	Order any(Long id) {
		return orders.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("Order"));
	}

	/** Refuses an order that is paid, cancelled or voided. */
	Order open(Long id) {
		Order order = any(id);
		checkOpen(order);
		return order;
	}

	static void checkOpen(Order order) {
		if (!order.isOpen()) {
			throw new ApiException(ErrorCode.INVALID_ORDER_STATUS,
					"This order is " + order.getStatus().name().toLowerCase() + ", so it cannot be changed.");
		}
	}

	static OrderLine line(Order order, Long lineId) {
		return order.getLines()
			.stream()
			.filter(line -> line.getId().equals(lineId))
			.findFirst()
			.orElseThrow(() -> new NotFoundException("Order line"));
	}

}
