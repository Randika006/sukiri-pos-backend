package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.TaxInvoiceRequest;
import com.sukiri.pos.dto.response.TaxInvoiceResponse;
import java.util.Optional;

public interface TaxInvoiceService {

	Optional<TaxInvoiceResponse> ofOrder(Long orderId);

	/** Issues and prints the invoice. An order that already has one keeps it (TAX-09). */
	TaxInvoiceResponse issue(Long orderId, TaxInvoiceRequest request);

	/** Prints it again, marked as a copy or as cancelled. */
	TaxInvoiceResponse printCopy(Long orderId);

}
