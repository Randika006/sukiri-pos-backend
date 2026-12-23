package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.KotSendRequest;
import com.sukiri.pos.dto.request.LineCancelRequest;
import com.sukiri.pos.dto.request.OrderCancelRequest;
import com.sukiri.pos.dto.response.KotResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.dto.response.PrintJobResponse;
import com.sukiri.pos.service.KotService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Open to all staff. Cancelling what the kitchen already has also needs an admin's approval in the request. */
@RestController
@RequestMapping("/api")
class KotController {

	private final KotService service;

	KotController(KotService service) {
		this.service = service;
	}

	@PostMapping("/orders/{id}/kots")
	OrderResponse send(@PathVariable Long id, @Valid @RequestBody KotSendRequest request) {
		return service.send(id, request);
	}

	@GetMapping("/orders/{id}/kots")
	List<KotResponse> ofOrder(@PathVariable Long id) {
		return service.ofOrder(id);
	}

	@PostMapping("/orders/{id}/lines/{lineId}/cancel")
	OrderResponse cancelLine(@PathVariable Long id, @PathVariable Long lineId,
			@Valid @RequestBody LineCancelRequest request, HttpServletRequest http) {
		return service.cancelLine(id, lineId, request, http.getRemoteAddr());
	}

	@PostMapping("/orders/{id}/cancel")
	OrderResponse cancelOrder(@PathVariable Long id, @Valid @RequestBody OrderCancelRequest request,
			HttpServletRequest http) {
		return service.cancelOrder(id, request, http.getRemoteAddr());
	}

	@PostMapping("/kots/{id}/reprint")
	PrintJobResponse reprint(@PathVariable Long id) {
		return service.reprint(id);
	}

	@GetMapping("/print-jobs/{id}")
	PrintJobResponse printJob(@PathVariable Long id) {
		return service.printJob(id);
	}

}
