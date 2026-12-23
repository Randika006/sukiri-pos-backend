package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.TaxInvoiceRequest;
import com.sukiri.pos.dto.response.TaxInvoiceResponse;
import com.sukiri.pos.service.TaxInvoiceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Open to all staff, because a buyer asks for the invoice at the till. */
@RestController
@RequestMapping("/api/orders/{id}/tax-invoice")
class TaxInvoiceController {

	private final TaxInvoiceService service;

	TaxInvoiceController(TaxInvoiceService service) {
		this.service = service;
	}

	/** Answers 204 when the order has none. */
	@GetMapping
	ResponseEntity<TaxInvoiceResponse> taxInvoice(@PathVariable Long id) {
		return service.ofOrder(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
	}

	@PostMapping
	TaxInvoiceResponse issue(@PathVariable Long id, @Valid @RequestBody TaxInvoiceRequest request) {
		return service.issue(id, request);
	}

	@PostMapping("/print")
	TaxInvoiceResponse printCopy(@PathVariable Long id) {
		return service.printCopy(id);
	}

}
