package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.CustomerCreateRequest;
import com.sukiri.pos.dto.request.CustomerUpdateRequest;
import com.sukiri.pos.dto.request.PageRequestParams;
import com.sukiri.pos.dto.response.CustomerResponse;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.service.CustomerService;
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

	CustomerController(CustomerService service) {
		this.service = service;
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
