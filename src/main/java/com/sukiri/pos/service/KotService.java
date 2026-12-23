package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.KotSendRequest;
import com.sukiri.pos.dto.request.LineCancelRequest;
import com.sukiri.pos.dto.request.OrderCancelRequest;
import com.sukiri.pos.dto.response.KotResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.dto.response.PrintJobResponse;
import java.util.List;

/** Kitchen tickets, and cancelling, which prints one. {@code device} limits wrong approval passwords. */
public interface KotService {

	/** Issues a ticket for the lines not yet sent, and deducts their stock, or does nothing at all (STK-06). */
	OrderResponse send(Long orderId, KotSendRequest request);

	/** Cancels a line already sent. Its stock is not returned (STK-09). */
	OrderResponse cancelLine(Long orderId, Long lineId, LineCancelRequest request, String device);

	/** Cancels an order that is not yet paid. */
	OrderResponse cancelOrder(Long orderId, OrderCancelRequest request, String device);

	List<KotResponse> ofOrder(Long orderId);

	/** Prints a ticket again, marked REPRINT. Never touches stock (KOT-07). */
	PrintJobResponse reprint(Long kotId);

	PrintJobResponse printJob(Long id);

}
