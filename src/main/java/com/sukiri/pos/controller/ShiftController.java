package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.CashMovementRequest;
import com.sukiri.pos.dto.request.PageRequestParams;
import com.sukiri.pos.dto.request.ShiftCloseRequest;
import com.sukiri.pos.dto.request.ShiftOpenRequest;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.dto.response.PrintJobResponse;
import com.sukiri.pos.dto.response.ShiftResponse;
import com.sukiri.pos.dto.response.ShiftSummaryResponse;
import com.sukiri.pos.service.ShiftService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The service lets cashiers use only their own shifts. */
@RestController
@RequestMapping("/api/shifts")
class ShiftController {

	private final ShiftService service;

	ShiftController(ShiftService service) {
		this.service = service;
	}

	/** Answers 204 when the user has no open shift. */
	@GetMapping("/current")
	ResponseEntity<ShiftResponse> current() {
		return service.current().map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
	}

	@GetMapping
	@PreAuthorize("hasRole('ADMIN')")
	PageResponse<ShiftSummaryResponse> list(@Valid PageRequestParams page) {
		return service.list(page.toPageable());
	}

	@GetMapping("/{id}")
	ShiftResponse get(@PathVariable Long id) {
		return service.get(id);
	}

	@PostMapping
	ResponseEntity<ShiftResponse> open(@Valid @RequestBody ShiftOpenRequest request) {
		ShiftResponse opened = service.open(request);
		return ResponseEntity.created(URI.create("/api/shifts/" + opened.id())).body(opened);
	}

	@PostMapping("/{id}/movements")
	ShiftResponse addMovement(@PathVariable Long id, @Valid @RequestBody CashMovementRequest request) {
		return service.addMovement(id, request);
	}

	@PostMapping("/{id}/close")
	ShiftResponse close(@PathVariable Long id, @Valid @RequestBody ShiftCloseRequest request) {
		return service.close(id, request);
	}

	@PostMapping("/{id}/report/print")
	PrintJobResponse reprintReport(@PathVariable Long id) {
		return service.reprintReport(id);
	}

}
