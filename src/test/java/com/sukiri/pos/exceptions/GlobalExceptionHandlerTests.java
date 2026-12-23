package com.sukiri.pos.exceptions;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sukiri.pos.config.AppProperties;
import com.sukiri.pos.config.JacksonConfig;
import com.sukiri.pos.config.WebConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = GlobalExceptionHandlerTests.SampleController.class)
@Import({ GlobalExceptionHandlerTests.SampleController.class, WebConfig.class, JacksonConfig.class })
@EnableConfigurationProperties(AppProperties.class)
@ActiveProfiles("test")
class GlobalExceptionHandlerTests {

	@Autowired
	private MockMvc mvc;

	@Test
	void sendsDecimalsAsPlainStrings() throws Exception {
		mvc.perform(get("/api/sample/money"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.price").value("1200.00"))
			.andExpect(jsonPath("$.large").value("1000"));
	}

	@Test
	void readsDecimalsFromStrings() throws Exception {
		mvc.perform(post("/api/sample").contentType(MediaType.APPLICATION_JSON)
			.content("{\"name\":\"Kottu\",\"price\":\"1200.10\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.price").value("1200.10"));
	}

	@Test
	void reportsFieldErrors() throws Exception {
		mvc.perform(post("/api/sample").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
			.andExpect(status().isBadRequest())
			.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
			.andExpect(jsonPath("$.errors[0].field").value("name"));
	}

	@Test
	void reportsUnreadableJson() throws Exception {
		mvc.perform(post("/api/sample").contentType(MediaType.APPLICATION_JSON).content("{"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
	}

	@Test
	void includesDetailsOfBusinessErrors() throws Exception {
		mvc.perform(get("/api/sample/fail/details"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"))
			.andExpect(jsonPath("$.tills[0]").value("Till 1"));
	}

	@Test
	void mapsKnownFailures() throws Exception {
		mvc.perform(get("/api/sample/fail/missing"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"))
			.andExpect(jsonPath("$.detail").value("Customer was not found."));
		mvc.perform(get("/api/sample/fail/stale"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("STALE_DATA"));
		mvc.perform(get("/api/sample/fail/lock"))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
	}

	@Test
	void mapsErrorsRaisedBySpring() throws Exception {
		mvc.perform(get("/api/nowhere"))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mvc.perform(delete("/api/sample"))
			.andExpect(status().isMethodNotAllowed())
			.andExpect(jsonPath("$.code").value("REQUEST_NOT_SUPPORTED"));
	}

	@Test
	void hidesInternalDetails() throws Exception {
		mvc.perform(get("/api/sample/fail/bug"))
			.andExpect(status().isInternalServerError())
			.andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
			.andExpect(jsonPath("$.reference").isNotEmpty())
			.andExpect(content().string(not(containsString("secret"))));
	}

	@Test
	void allowsOnlyTheConfiguredFrontend() throws Exception {
		mvc.perform(options("/api/sample").header("Origin", "http://localhost:5173")
			.header("Access-Control-Request-Method", "POST"))
			.andExpect(status().isOk())
			.andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
			.andExpect(header().string("Access-Control-Allow-Credentials", "true"));
		mvc.perform(options("/api/sample").header("Origin", "http://example.com")
			.header("Access-Control-Request-Method", "POST")).andExpect(status().isForbidden());
	}

	@RestController
	static class SampleController {

		record Sample(@NotBlank String name, BigDecimal price) {
		}

		@GetMapping("/api/sample/money")
		Map<String, BigDecimal> money() {
			return Map.of("price", new BigDecimal("1200.00"), "large", new BigDecimal("1E+3"));
		}

		@PostMapping("/api/sample")
		Sample create(@Valid @RequestBody Sample sample) {
			return sample;
		}

		@GetMapping("/api/sample/fail/{kind}")
		void fail(@PathVariable String kind) {
			throw switch (kind) {
				case "missing" -> new NotFoundException("Customer");
				case "stale" -> new ObjectOptimisticLockingFailureException("Customer", 1L);
				case "lock" -> new CannotAcquireLockException("deadlock");
				case "details" ->
					new ApiException(ErrorCode.CONCURRENT_UPDATE, "Busy", Map.of("tills", List.of("Till 1")));
				default -> new IllegalStateException("secret");
			};
		}

	}

}
