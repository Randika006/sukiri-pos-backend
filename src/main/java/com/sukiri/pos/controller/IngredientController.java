package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.AdjustmentRequest;
import com.sukiri.pos.dto.request.DeliveryRequest;
import com.sukiri.pos.dto.request.IngredientCreateRequest;
import com.sukiri.pos.dto.request.IngredientUpdateRequest;
import com.sukiri.pos.dto.request.PageRequestParams;
import com.sukiri.pos.dto.request.WastageRequest;
import com.sukiri.pos.dto.response.IngredientResponse;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.dto.response.StockMovementResponse;
import com.sukiri.pos.service.IngredientService;
import com.sukiri.pos.service.StockService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ingredients")
@PreAuthorize("hasRole('ADMIN')")
class IngredientController {

	private final IngredientService ingredients;

	private final StockService stock;

	IngredientController(IngredientService ingredients, StockService stock) {
		this.ingredients = ingredients;
		this.stock = stock;
	}

	@GetMapping
	PageResponse<IngredientResponse> search(@RequestParam(defaultValue = "") String search,
			@RequestParam(defaultValue = "false") boolean includeInactive, @Valid PageRequestParams page) {
		return ingredients.search(search, includeInactive, page.toPageable());
	}

	@GetMapping("/{id}")
	IngredientResponse get(@PathVariable Long id) {
		return ingredients.get(id);
	}

	@PostMapping
	ResponseEntity<IngredientResponse> create(@Valid @RequestBody IngredientCreateRequest request) {
		IngredientResponse created = ingredients.create(request);
		return ResponseEntity.created(URI.create("/api/ingredients/" + created.id())).body(created);
	}

	@PutMapping("/{id}")
	IngredientResponse update(@PathVariable Long id, @Valid @RequestBody IngredientUpdateRequest request) {
		return ingredients.update(id, request);
	}

	@PostMapping("/{id}/deliveries")
	@ResponseStatus(HttpStatus.CREATED)
	StockMovementResponse receive(@PathVariable Long id, @Valid @RequestBody DeliveryRequest request) {
		return stock.receive(id, request);
	}

	@PostMapping("/{id}/wastage")
	@ResponseStatus(HttpStatus.CREATED)
	StockMovementResponse recordWastage(@PathVariable Long id, @Valid @RequestBody WastageRequest request) {
		return stock.recordWastage(id, request);
	}

	@PostMapping("/{id}/adjustments")
	@ResponseStatus(HttpStatus.CREATED)
	StockMovementResponse adjust(@PathVariable Long id, @Valid @RequestBody AdjustmentRequest request) {
		return stock.adjust(id, request);
	}

	@GetMapping("/{id}/movements")
	PageResponse<StockMovementResponse> movements(@PathVariable Long id, @Valid PageRequestParams page) {
		return stock.movements(id, page.toPageable());
	}

}
