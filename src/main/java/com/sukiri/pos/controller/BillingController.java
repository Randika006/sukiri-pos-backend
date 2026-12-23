package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.OrderVoidRequest;
import com.sukiri.pos.dto.request.PaymentRequest;
import com.sukiri.pos.dto.response.BillPreviewResponse;
import com.sukiri.pos.dto.response.BillResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.service.BillingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Open to all staff. Payments and voids also need an open shift, and a void needs an admin's approval. */
@RestController
@RequestMapping("/api/orders/{id}")
class BillingController {

	private final BillingService service;

	BillingController(BillingService service) {
		this.service = service;
	}

	/** Answers 204 when there is no bill yet. */
	@GetMapping("/bill")
	ResponseEntity<BillResponse> bill(@PathVariable Long id) {
		return service.ofOrder(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
	}

	@GetMapping("/bill/preview")
	BillPreviewResponse preview(@PathVariable Long id) {
		return service.preview(id);
	}

	@PostMapping("/bill/print")
	BillResponse print(@PathVariable Long id) {
		return service.print(id);
	}

	@PostMapping("/payment")
	OrderResponse pay(@PathVariable Long id, @Valid @RequestBody PaymentRequest request) {
		return service.pay(id, request);
	}

	@PostMapping("/void")
	OrderResponse voidOrder(@PathVariable Long id, @Valid @RequestBody OrderVoidRequest request,
			HttpServletRequest http) {
		return service.voidOrder(id, request, http.getRemoteAddr());
	}

}
