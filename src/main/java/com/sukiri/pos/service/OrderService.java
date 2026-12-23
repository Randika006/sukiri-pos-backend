package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.DiscountRequest;
import com.sukiri.pos.dto.request.OrderCancelRequest;
import com.sukiri.pos.dto.request.OrderCreateRequest;
import com.sukiri.pos.dto.request.OrderDetailsRequest;
import com.sukiri.pos.dto.request.OrderLineAddRequest;
import com.sukiri.pos.dto.request.OrderLineRemoveRequest;
import com.sukiri.pos.dto.request.OrderLineUpdateRequest;
import com.sukiri.pos.dto.request.OrderSearch;
import com.sukiri.pos.dto.response.CustomerOrdersResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.dto.response.OrderSummaryResponse;
import com.sukiri.pos.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

/** Every change returns the whole order with its new totals. {@code device} limits wrong approval passwords. */
public interface OrderService {

	PageResponse<OrderSummaryResponse> search(OrderSearch search, Pageable page);

	CustomerOrdersResponse ordersOfCustomer(Long customerId, Pageable page);

	OrderResponse get(Long id);

	OrderResponse create(OrderCreateRequest request);

	OrderResponse updateDetails(Long id, OrderDetailsRequest request);

	OrderResponse addLine(Long id, OrderLineAddRequest request);

	OrderResponse updateLine(Long id, Long lineId, OrderLineUpdateRequest request, String device);

	OrderResponse removeLine(Long id, Long lineId, OrderLineRemoveRequest request, String device);

	OrderResponse discountOrder(Long id, DiscountRequest request, String device);

	OrderResponse discountLine(Long id, Long lineId, DiscountRequest request, String device);

	/** Cancels an order that has not been sent to the kitchen. */
	OrderResponse cancel(Long id, OrderCancelRequest request);

}
