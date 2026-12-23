package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.DiscountRequest;
import com.sukiri.pos.dto.request.OrderCreateRequest;
import com.sukiri.pos.dto.request.OrderDetailsRequest;
import com.sukiri.pos.dto.request.OrderLineAddRequest;
import com.sukiri.pos.dto.request.OrderLineRemoveRequest;
import com.sukiri.pos.dto.request.OrderLineUpdateRequest;
import com.sukiri.pos.dto.request.OrderSearch;
import com.sukiri.pos.dto.request.PageRequestParams;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.dto.response.OrderSummaryResponse;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Open to all staff. A discount above the cashier limit also needs an admin's approval in the request. */
@RestController
@RequestMapping("/api/orders")
class OrderController {

	private final OrderService service;

	OrderController(OrderService service) {
		this.service = service;
	}

	@GetMapping
	PageResponse<OrderSummaryResponse> search(@Valid OrderSearch search, @Valid PageRequestParams page) {
		return service.search(search, page.toPageable());
	}

	@GetMapping("/{id}")
	OrderResponse get(@PathVariable Long id) {
		return service.get(id);
	}

	/** Without content when no order was saved with this key */
	@GetMapping("/by-key/{requestKey}")
	ResponseEntity<OrderResponse> byKey(@PathVariable UUID requestKey) {
		return service.findByRequestKey(requestKey)
			.map(ResponseEntity::ok)
			.orElseGet(() -> ResponseEntity.noContent().build());
	}

	@PostMapping
	ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderCreateRequest request) {
		OrderResponse created = service.create(request);
		return ResponseEntity.created(URI.create("/api/orders/" + created.id())).body(created);
	}

	@PatchMapping("/{id}")
	OrderResponse updateDetails(@PathVariable Long id, @Valid @RequestBody OrderDetailsRequest request) {
		return service.updateDetails(id, request);
	}

	@PostMapping("/{id}/lines")
	OrderResponse addLine(@PathVariable Long id, @Valid @RequestBody OrderLineAddRequest request) {
		return service.addLine(id, request);
	}

	@PutMapping("/{id}/lines/{lineId}")
	OrderResponse updateLine(@PathVariable Long id, @PathVariable Long lineId,
			@Valid @RequestBody OrderLineUpdateRequest request, HttpServletRequest http) {
		return service.updateLine(id, lineId, request, http.getRemoteAddr());
	}

	@DeleteMapping("/{id}/lines/{lineId}")
	OrderResponse removeLine(@PathVariable Long id, @PathVariable Long lineId,
			@Valid @RequestBody(required = false) OrderLineRemoveRequest request, HttpServletRequest http) {
		return service.removeLine(id, lineId, request, http.getRemoteAddr());
	}

	@PutMapping("/{id}/discount")
	OrderResponse discountOrder(@PathVariable Long id, @Valid @RequestBody DiscountRequest request,
			HttpServletRequest http) {
		return service.discountOrder(id, request, http.getRemoteAddr());
	}

	@PutMapping("/{id}/lines/{lineId}/discount")
	OrderResponse discountLine(@PathVariable Long id, @PathVariable Long lineId,
			@Valid @RequestBody DiscountRequest request, HttpServletRequest http) {
		return service.discountLine(id, lineId, request, http.getRemoteAddr());
	}

}
