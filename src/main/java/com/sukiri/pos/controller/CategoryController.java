package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.CategoryCreateRequest;
import com.sukiri.pos.dto.request.CategoryUpdateRequest;
import com.sukiri.pos.dto.response.CategoryResponse;
import com.sukiri.pos.service.CategoryService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/categories")
class CategoryController {

	private final CategoryService service;

	CategoryController(CategoryService service) {
		this.service = service;
	}

	@GetMapping
	List<CategoryResponse> list(@RequestParam(defaultValue = "false") boolean includeInactive) {
		return service.list(includeInactive);
	}

	@GetMapping("/{id}")
	CategoryResponse get(@PathVariable Long id) {
		return service.get(id);
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMIN')")
	ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryCreateRequest request) {
		CategoryResponse created = service.create(request);
		return ResponseEntity.created(URI.create("/api/categories/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	CategoryResponse update(@PathVariable Long id, @Valid @RequestBody CategoryUpdateRequest request) {
		return service.update(id, request);
	}

}
