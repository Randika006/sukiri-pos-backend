package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.CustomerCreateRequest;
import com.sukiri.pos.dto.request.CustomerUpdateRequest;
import com.sukiri.pos.dto.request.PageRequestParams;
import com.sukiri.pos.dto.response.CustomerOrdersResponse;
import com.sukiri.pos.dto.response.CustomerResponse;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.service.CustomerService;
import com.sukiri.pos.service.OrderService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Open to all staff (CUS-01). */
@RestController
@RequestMapping("/api/customers")
class CustomerController {

	private final CustomerService service;

	private final OrderService orders;

	CustomerController(CustomerService service, OrderService orders) {
		this.service = service;
		this.orders = orders;
	}

	@GetMapping
	PageResponse<CustomerResponse> search(@RequestParam(defaultValue = "") String search,
			@RequestParam(defaultValue = "false") boolean includeInactive, @Valid PageRequestParams page) {
		return service.search(search, includeInactive, page.toPageable());
	}

	@GetMapping("/{id}")
	CustomerResponse get(@PathVariable Long id) {
		return service.get(id);
	}

	@GetMapping("/{id}/orders")
	CustomerOrdersResponse orders(@PathVariable Long id, @Valid PageRequestParams page) {
		return orders.ordersOfCustomer(id, page.toPageable());
	}

	@PostMapping
	ResponseEntity<CustomerResponse> create(@Valid @RequestBody CustomerCreateRequest request) {
		CustomerResponse created = service.create(request);
		return ResponseEntity.created(URI.create("/api/customers/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	CustomerResponse update(@PathVariable Long id, @Valid @RequestBody CustomerUpdateRequest request) {
		return service.update(id, request);
	}

}
