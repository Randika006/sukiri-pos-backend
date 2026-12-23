package com.sukiri.pos.controller;

import com.sukiri.pos.dto.response.LowStockResponse;
import com.sukiri.pos.service.IngredientService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
class ReportController {

	private final IngredientService ingredients;

	ReportController(IngredientService ingredients) {
		this.ingredients = ingredients;
	}

	@GetMapping("/low-stock")
	List<LowStockResponse> lowStock() {
		return ingredients.lowStock();
	}

}
