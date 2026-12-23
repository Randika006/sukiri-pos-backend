package com.sukiri.pos.dto.request;

import com.sukiri.pos.entity.OrderStatus;
import java.time.LocalDate;

/**
 * Every filter is optional.
 * @param open true for orders that are not yet paid or cancelled
 * @param date the day the order was created, in Sri Lanka
 */
public record OrderSearch(Long number, OrderStatus status, Boolean open, LocalDate date, Long customerId) {

	public OrderSearch {
		open = open != null && open;
	}

}
