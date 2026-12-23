package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.PaymentRequest;
import com.sukiri.pos.dto.response.BillResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import java.util.Optional;

public interface BillingService {

	/** Empty until the bill was printed or the order was paid */
	Optional<BillResponse> ofOrder(Long orderId);

	/** Prints the bill as it is now, marked unpaid, revised, paid, copy or void. */
	BillResponse print(Long orderId);

	/** Takes the whole amount, closes the order to changes and prints the paid bill. Stock does not change (STK-02). */
	OrderResponse pay(Long orderId, PaymentRequest request);

}
