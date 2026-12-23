package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.PasswordResetRequest;
import com.sukiri.pos.dto.request.UserCreateRequest;
import com.sukiri.pos.dto.request.UserUpdateRequest;
import com.sukiri.pos.dto.response.UserResponse;
import com.sukiri.pos.service.UserService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
class UserController {

	private final UserService service;

	UserController(UserService service) {
		this.service = service;
	}

	@GetMapping
	List<UserResponse> list() {
		return service.list();
	}

	@GetMapping("/{id}")
	UserResponse get(@PathVariable Long id) {
		return service.get(id);
	}

	@PostMapping
	ResponseEntity<UserResponse> create(@Valid @RequestBody UserCreateRequest request) {
		UserResponse created = service.create(request);
		return ResponseEntity.created(URI.create("/api/users/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	UserResponse update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
		return service.update(id, request);
	}

	@PutMapping("/{id}/password")
	UserResponse resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordResetRequest request) {
		return service.resetPassword(id, request);
	}

}
