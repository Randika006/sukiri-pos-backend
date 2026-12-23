package com.sukiri.pos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sukiri.pos.dto.request.DeliveryRequest;
import com.sukiri.pos.dto.request.IngredientCreateRequest;
import com.sukiri.pos.dto.request.IngredientUpdateRequest;
import com.sukiri.pos.dto.request.WastageRequest;
import com.sukiri.pos.dto.response.StockMovementResponse;
import com.sukiri.pos.entity.Unit;
import com.sukiri.pos.exceptions.InsufficientStockException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Threads need committed data, so nothing is rolled back here. The ingredient stays in the test database as an inactive
 * record with a unique name, because the application account may not delete it.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StockConcurrencyTests {

	private static final int TILLS = 8;

	@Autowired
	private IngredientService ingredients;

	@Autowired
	private StockService stock;

	@Autowired
	private JdbcTemplate jdbc;

	private long id;

	private String name;

	@BeforeEach
	void addStock() {
		name = "Concurrency " + UUID.randomUUID();
		id = ingredients.create(new IngredientCreateRequest(name, Unit.GRAM, BigDecimal.ZERO)).id();
		stock.receive(id, new DeliveryRequest(UUID.randomUUID(), new BigDecimal("100"), new BigDecimal("50"),
				BigDecimal.ZERO, true));
	}

	@AfterEach
	void deactivate() {
		ingredients.update(id, new IngredientUpdateRequest(name, Unit.GRAM, BigDecimal.ZERO, false,
				ingredients.get(id).version()));
	}

	@Test
	void theLastStockIsUsedOnlyOnce() throws Exception {
		List<Object> results = atTheSameTime(
				() -> stock.recordWastage(id, new WastageRequest(UUID.randomUUID(), new BigDecimal("60"), null)));

		assertThat(results).filteredOn(StockMovementResponse.class::isInstance).hasSize(1);
		assertThat(results).filteredOn(InsufficientStockException.class::isInstance).hasSize(TILLS - 1);
		assertThat(ingredients.get(id).quantity()).isEqualByComparingTo("40");
	}

	@Test
	void theSameKeySentTogetherChangesStockOnce() throws Exception {
		WastageRequest request = new WastageRequest(UUID.randomUUID(), new BigDecimal("10"), null);

		List<Object> results = atTheSameTime(() -> stock.recordWastage(id, request));

		assertThat(results).allSatisfy(result -> assertThat(result).isInstanceOf(StockMovementResponse.class));
		assertThat(results).extracting(result -> ((StockMovementResponse) result).id()).containsOnly(
				((StockMovementResponse) results.getFirst()).id());
		assertThat(ingredients.get(id).quantity()).isEqualByComparingTo("90");
	}

	@Test
	void stockHistoryCannotBeRewritten() {
		assertThatThrownBy(() -> jdbc.update("UPDATE stock_movement SET reason = 'x' WHERE ingredient_id = ?", id))
			.rootCause()
			.hasMessageContaining("denied");
		assertThatThrownBy(() -> jdbc.update("DELETE FROM stock_movement WHERE ingredient_id = ?", id)).rootCause()
			.hasMessageContaining("denied");
	}

	/** Runs the action once per till and returns each result or exception. */
	private static List<Object> atTheSameTime(Callable<?> action) throws InterruptedException {
		CountDownLatch start = new CountDownLatch(1);
		try (ExecutorService tills = Executors.newFixedThreadPool(TILLS)) {
			List<Future<?>> futures = new ArrayList<>();
			for (int i = 0; i < TILLS; i++) {
				futures.add(tills.submit(() -> {
					start.await();
					return action.call();
				}));
			}
			start.countDown();
			List<Object> results = new ArrayList<>();
			for (Future<?> future : futures) {
				try {
					results.add(future.get());
				}
				catch (ExecutionException exception) {
					results.add(exception.getCause());
				}
			}
			return results;
		}
	}

}
