package com.sukiri.pos.controller;

import com.sukiri.pos.dto.request.RevenueReportRequest;
import com.sukiri.pos.dto.response.DayEndResponse;
import com.sukiri.pos.dto.response.LowStockResponse;
import com.sukiri.pos.dto.response.PrintJobResponse;
import com.sukiri.pos.dto.response.RevenueReportResponse;
import com.sukiri.pos.service.IngredientService;
import com.sukiri.pos.service.ReportService;
import com.sukiri.pos.service.export.RevenueCsv;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Cashiers see only the low stock report. */
@RestController
@RequestMapping("/api/reports")
class ReportController {

	private final IngredientService ingredients;

	private final ReportService service;

	ReportController(IngredientService ingredients, ReportService service) {
		this.ingredients = ingredients;
		this.service = service;
	}

	@GetMapping("/low-stock")
	List<LowStockResponse> lowStock() {
		return ingredients.lowStock();
	}

	@GetMapping("/revenue")
	@PreAuthorize("hasRole('ADMIN')")
	RevenueReportResponse revenue(@Valid RevenueReportRequest request) {
		return service.revenue(request);
	}

	@GetMapping("/revenue.csv")
	@PreAuthorize("hasRole('ADMIN')")
	ResponseEntity<byte[]> revenueCsv(@Valid RevenueReportRequest request) {
		RevenueReportResponse report = service.revenue(request);
		String name = "revenue-" + report.from() + "-to-" + report.to() + ".csv";
		return ResponseEntity.ok()
			.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
			.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
			.body(RevenueCsv.of(report).getBytes(StandardCharsets.UTF_8));
	}

	@GetMapping("/day-end")
	@PreAuthorize("hasRole('ADMIN')")
	DayEndResponse dayEnd(@RequestParam LocalDate date) {
		return service.dayEnd(date);
	}

	@PostMapping("/day-end/print")
	@PreAuthorize("hasRole('ADMIN')")
	PrintJobResponse printDayEnd(@RequestParam LocalDate date) {
		return service.printDayEnd(date);
	}

}
