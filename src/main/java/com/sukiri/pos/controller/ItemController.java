package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.ItemAvailabilityRequest;
import com.sukiri.pos.dto.request.ItemCreateRequest;
import com.sukiri.pos.dto.request.ItemUpdateRequest;
import com.sukiri.pos.dto.request.PageRequestParams;
import com.sukiri.pos.dto.request.RecipeRequest;
import com.sukiri.pos.dto.response.ItemResponse;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.dto.response.RecipeResponse;
import com.sukiri.pos.service.ItemService;
import com.sukiri.pos.service.RecipeService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/items")
class ItemController {

	private final ItemService items;

	private final RecipeService recipes;

	ItemController(ItemService items, RecipeService recipes) {
		this.items = items;
		this.recipes = recipes;
	}

	@GetMapping
	PageResponse<ItemResponse> search(@RequestParam(defaultValue = "") String search,
			@RequestParam(required = false) Long categoryId,
			@RequestParam(defaultValue = "false") boolean includeInactive, @Valid PageRequestParams page) {
		return items.search(search, categoryId, includeInactive, page.toPageable());
	}

	@GetMapping("/{id}")
	ItemResponse get(@PathVariable Long id) {
		return items.get(id);
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMIN')")
	ResponseEntity<ItemResponse> create(@Valid @RequestBody ItemCreateRequest request) {
		ItemResponse created = items.create(request);
		return ResponseEntity.created(URI.create("/api/items/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	ItemResponse update(@PathVariable Long id, @Valid @RequestBody ItemUpdateRequest request) {
		return items.update(id, request);
	}

	@PatchMapping("/{id}/availability")
	@PreAuthorize("hasRole('ADMIN')")
	ItemResponse setAvailable(@PathVariable Long id, @Valid @RequestBody ItemAvailabilityRequest request) {
		return items.setAvailable(id, request.available());
	}

	@GetMapping("/{id}/recipe")
	@PreAuthorize("hasRole('ADMIN')")
	RecipeResponse getRecipe(@PathVariable Long id) {
		return recipes.get(id);
	}

	@PutMapping("/{id}/recipe")
	@PreAuthorize("hasRole('ADMIN')")
	RecipeResponse replaceRecipe(@PathVariable Long id, @Valid @RequestBody RecipeRequest request) {
		return recipes.replace(id, request);
	}

}
