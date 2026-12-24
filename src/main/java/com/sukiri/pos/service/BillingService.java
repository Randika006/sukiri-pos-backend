package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.OrderVoidRequest;
import com.sukiri.pos.dto.request.PaymentRequest;
import com.sukiri.pos.dto.response.BillPreviewResponse;
import com.sukiri.pos.dto.response.BillResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import java.util.Optional;

public interface BillingService {

	/** Empty until the bill was printed or the order was paid */
	Optional<BillResponse> ofOrder(Long orderId);

	/** The bill as {@link #print} would print it now. Nothing is saved, so a later print is not marked as a copy (BILL-13). */
	BillPreviewResponse preview(Long orderId);

	/** Prints the bill as it is now, marked unpaid, revised, paid, copy or void. */
	BillResponse print(Long orderId);

	/**
	 * Takes the whole amount, closes the order to changes and prints the paid bill. Stock does not change (STK-02),
	 * unless the request also sends a takeaway order to the kitchen. Then both happen, or neither (PAY-10).
	 */
	OrderResponse pay(Long orderId, PaymentRequest request);

	/**
	 * Reverses a paid order on the day of payment, with an admin's approval. Stock is not returned (VOID-09).
	 * @param device limits wrong approval passwords
	 */
	OrderResponse voidOrder(Long orderId, OrderVoidRequest request, String device);

}
