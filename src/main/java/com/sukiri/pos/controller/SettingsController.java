package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.SettingsUpdateRequest;
import com.sukiri.pos.dto.response.SettingsResponse;
import com.sukiri.pos.service.SettingsService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings")
class SettingsController {

	private final SettingsService service;

	SettingsController(SettingsService service) {
		this.service = service;
	}

	@GetMapping
	SettingsResponse get() {
		return service.get();
	}

	@PutMapping
	@PreAuthorize("hasRole('ADMIN')")
	SettingsResponse update(@Valid @RequestBody SettingsUpdateRequest request) {
		return service.update(request);
	}

}
