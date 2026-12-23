package com.sukiri.pos.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.sukiri.pos.TestUsers;
import com.sukiri.pos.dto.request.OrderCancelRequest;
import com.sukiri.pos.dto.request.OrderCreateRequest;
import com.sukiri.pos.dto.request.OrderLineAddRequest;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.entity.Category;
import com.sukiri.pos.entity.Ingredient;
import com.sukiri.pos.entity.Item;
import com.sukiri.pos.entity.OrderType;
import com.sukiri.pos.entity.RecipeLine;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.Unit;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.repo.CategoryRepository;
import com.sukiri.pos.repo.IngredientRepository;
import com.sukiri.pos.repo.ItemRepository;
import com.sukiri.pos.repo.RecipeLineRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutorService;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

/** Threads need committed data, so nothing is rolled back here. What is left behind is inactive or cancelled. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderConcurrencyTests {

	private static final int TILLS = 8;

	@Autowired
	private OrderService orders;

	@Autowired
	private UserRepository users;

	@Autowired
	private CategoryRepository categories;

	@Autowired
	private IngredientRepository ingredients;

	@Autowired
	private ItemRepository items;

	@Autowired
	private RecipeLineRepository recipeLines;

	@Autowired
	private JdbcTemplate jdbc;

	private User user;

	private Item item;

	private Ingredient ingredient;

	private Long orderId;

	@BeforeEach
	void addOrder() {
		String unique = " " + UUID.randomUUID();
		user = users.save(TestUsers.create("Concurrency", Role.ADMIN));
		SecurityContextHolder.getContext().setAuthentication(CurrentUser.authenticationOf(user));
		Category category = new Category();
		category.setName("Concurrency" + unique);
		category = categories.save(category);
		ingredient = new Ingredient();
		ingredient.setName("Concurrency" + unique);
		ingredient.setUnit(Unit.GRAM);
		ingredient.setLowStockLevel(BigDecimal.ZERO);
		ingredient = ingredients.save(ingredient);
		item = new Item();
		item.setCategory(category);
		item.setName("Concurrency" + unique);
		item.setPrice(new BigDecimal("100.00"));
		item = items.save(item);
		recipeLines.save(new RecipeLine(item, ingredient, BigDecimal.ONE));
		orderId = orders.create(new OrderCreateRequest(UUID.randomUUID(), OrderType.TAKEAWAY, null, null,
				List.of(new OrderCreateRequest.Line(item.getId(), 1, null))))
			.id();
	}

	@AfterEach
	void deactivate() {
		orders.cancel(orderId, new OrderCancelRequest(null));
		jdbc.update("UPDATE item SET active = FALSE WHERE id = ?", item.getId());
		jdbc.update("UPDATE category SET active = FALSE WHERE id = ?", item.getCategory().getId());
		jdbc.update("UPDATE ingredient SET active = FALSE WHERE id = ?", ingredient.getId());
		jdbc.update("UPDATE users SET active = FALSE WHERE id = ?", user.getId());
		SecurityContextHolder.clearContext();
	}

	/** NFR-06 */
	@Test
	void noLineIsLostWhenTillsAddTogether() throws Exception {
		atTheSameTime(() -> orders.addLine(orderId, new OrderLineAddRequest(UUID.randomUUID(), item.getId(), 1, null)));

		OrderResponse order = orders.get(orderId);
		assertThat(order.lines()).hasSize(TILLS + 1);
		assertThat(order.grossSubtotal()).isEqualByComparingTo("900.00");
	}

	@Test
	void theSameLineSentTogetherIsAddedOnce() throws Exception {
		OrderLineAddRequest request = new OrderLineAddRequest(UUID.randomUUID(), item.getId(), 1, null);
		atTheSameTime(() -> orders.addLine(orderId, request));

		assertThat(orders.get(orderId).lines()).hasSize(2);
	}

	private static void atTheSameTime(Callable<?> action) throws Exception {
		try (ExecutorService tills = new DelegatingSecurityContextExecutorService(
				Executors.newFixedThreadPool(TILLS))) {
			List<Callable<Object>> actions = IntStream.range(0, TILLS).<Callable<Object>>mapToObj(till -> action::call)
				.toList();
			for (Future<Object> result : tills.invokeAll(actions)) {
				result.get();
			}
		}
	}

}
