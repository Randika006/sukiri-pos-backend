package com.sukiri.pos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sukiri.pos.TestUsers;
import com.sukiri.pos.dto.request.KotSendRequest;
import com.sukiri.pos.dto.request.OrderCancelRequest;
import com.sukiri.pos.dto.request.OrderCreateRequest;
import com.sukiri.pos.dto.request.OrderLineAddRequest;
import com.sukiri.pos.dto.request.PaymentRequest;
import com.sukiri.pos.dto.request.ShiftCloseRequest;
import com.sukiri.pos.dto.request.ShiftOpenRequest;
import com.sukiri.pos.dto.response.KotResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.dto.response.ShiftResponse;
import com.sukiri.pos.entity.Category;
import com.sukiri.pos.entity.Ingredient;
import com.sukiri.pos.entity.Item;
import com.sukiri.pos.entity.OrderStatus;
import com.sukiri.pos.entity.OrderType;
import com.sukiri.pos.entity.PaymentMethod;
import com.sukiri.pos.entity.PrintJobStatus;
import com.sukiri.pos.entity.Printer;
import com.sukiri.pos.entity.RecipeLine;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.ShiftStatus;
import com.sukiri.pos.entity.Unit;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.InsufficientStockException;
import com.sukiri.pos.repo.CategoryRepository;
import com.sukiri.pos.repo.IngredientRepository;
import com.sukiri.pos.repo.ItemRepository;
import com.sukiri.pos.repo.RecipeLineRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.printing.PrinterClient;
import com.sukiri.pos.service.printing.PrinterException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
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

	/** Keeps what would have been printed, and can be switched off. */
	static class RecordingPrinter implements PrinterClient {

		private final List<String> printed = new CopyOnWriteArrayList<>();

		private volatile boolean off;

		@Override
		public void print(Printer printer, String text) throws PrinterException {
			if (off) {
				throw new PrinterException("The kitchen printer is off.");
			}
			printed.add(text);
		}

		long printsOf(String text) {
			return printed.stream().filter(ticket -> ticket.contains(text)).count();
		}

	}

	@TestConfiguration
	static class PrinterConfiguration {

		@Bean
		@Primary
		RecordingPrinter recordingPrinter() {
			return new RecordingPrinter();
		}

	}

	@Autowired
	private OrderService orders;

	@Autowired
	private KotService kots;

	@Autowired
	private BillingService billing;

	@Autowired
	private ShiftService shifts;

	@Autowired
	private RecordingPrinter printer;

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
		if (orders.get(orderId).status() != OrderStatus.PAID) {
			kots.cancelOrder(orderId, new OrderCancelRequest("Test", null), "test");
		}
		jdbc.update("UPDATE ingredient SET quantity = 0 WHERE id = ?", ingredient.getId());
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

	private Long newOrder() {
		return orders.create(new OrderCreateRequest(UUID.randomUUID(), OrderType.TAKEAWAY, null, null,
				List.of(new OrderCreateRequest.Line(item.getId(), 1, null))))
			.id();
	}

	private void setStock(int quantity) {
		jdbc.update("UPDATE ingredient SET quantity = ? WHERE id = ?", quantity, ingredient.getId());
	}

	private BigDecimal stock() {
		return jdbc.queryForObject("SELECT quantity FROM ingredient WHERE id = ?", BigDecimal.class,
				ingredient.getId());
	}

	/** Acceptance scenario 6 */
	@Test
	void onlyOneTillGetsTheLastPortion() throws Exception {
		setStock(1);
		Long other = newOrder();
		List<Object> results = new CopyOnWriteArrayList<>();
		try (ExecutorService tills = new DelegatingSecurityContextExecutorService(Executors.newFixedThreadPool(2))) {
			List<Callable<Object>> sends = List.of(sending(orderId, results), sending(other, results));
			tills.invokeAll(sends);
		}

		assertThat(results).filteredOn(OrderResponse.class::isInstance).hasSize(1);
		assertThat(results).filteredOn(InsufficientStockException.class::isInstance).hasSize(1);
		assertThat(stock()).isEqualByComparingTo("0");
		kots.cancelOrder(other, new OrderCancelRequest("Test", null), "test");
	}

	private Callable<Object> sending(Long id, List<Object> results) {
		return () -> {
			try {
				return results.add(kots.send(id, new KotSendRequest(UUID.randomUUID())));
			}
			catch (InsufficientStockException exception) {
				return results.add(exception);
			}
		};
	}

	/** KOT-07 and KOT-09 */
	@Test
	void pressingSendManyTimesPrintsAndDeductsOnce() throws Exception {
		setStock(10);
		KotSendRequest request = new KotSendRequest(UUID.randomUUID());
		atTheSameTime(() -> kots.send(orderId, request));

		assertThat(stock()).isEqualByComparingTo("9");
		KotResponse ticket = printedTicket(PrintJobStatus.PRINTED);
		String number = "KOT: %04d".formatted(ticket.id());
		assertThat(printer.printsOf(number)).isEqualTo(1);

		kots.reprint(ticket.id());
		await(() -> printer.printsOf(number) == 2);
		assertThat(printer.printed.getLast()).contains("*** REPRINT ***");
		assertThat(stock()).isEqualByComparingTo("9");
	}

	/** KOT-06 */
	@Test
	void aPrinterFailureKeepsTheTicketAndIsNotRepeated() throws Exception {
		setStock(10);
		printer.off = true;
		try {
			kots.send(orderId, new KotSendRequest(UUID.randomUUID()));
			KotResponse failed = printedTicket(PrintJobStatus.FAILED);
			assertThat(failed.lastPrint().error()).isEqualTo("The kitchen printer is off.");
			assertThat(orders.get(orderId).status()).isEqualTo(OrderStatus.SENT);
			assertThat(stock()).isEqualByComparingTo("9");

			printer.off = false;
			kots.reprint(failed.id());
			assertThat(printedTicket(PrintJobStatus.PRINTED).lastPrint().heading()).isEqualTo("REPRINT");
			assertThat(printer.printsOf("KOT: %04d".formatted(failed.id()))).isEqualTo(1);
		}
		finally {
			printer.off = false;
		}
	}

	/** PAY-01, and bill numbers without gaps or repeats */
	@Test
	void anOrderIsPaidOnceWhenTillsPayTogether() throws Exception {
		setStock(10);
		kots.send(orderId, new KotSendRequest(UUID.randomUUID()));
		Long shift = shifts.open(new ShiftOpenRequest(BigDecimal.ZERO)).id();
		BigDecimal total = orders.get(orderId).total();
		PaymentRequest request = new PaymentRequest(UUID.randomUUID(), PaymentMethod.CASH, total, total, null, false);
		atTheSameTime(() -> billing.pay(orderId, request));

		Long number = billing.ofOrder(orderId).orElseThrow().number();
		await(() -> printer.printsOf("Bill: %06d".formatted(number)) == 1);
		ShiftResponse closed = shifts.close(shift, new ShiftCloseRequest(total, null));
		assertThat(closed.status()).isEqualTo(ShiftStatus.CLOSED);
	}

	/** PAY-10 */
	@Test
	void aTakeawayIsPaidAndSentOnceWhenPressedManyTimes() throws Exception {
		setStock(10);
		Long shift = shifts.open(new ShiftOpenRequest(BigDecimal.ZERO)).id();
		BigDecimal total = orders.get(orderId).total();
		PaymentRequest request = new PaymentRequest(UUID.randomUUID(), PaymentMethod.CASH, total, total, null, true);
		atTheSameTime(() -> billing.pay(orderId, request));

		assertThat(orders.get(orderId).status()).isEqualTo(OrderStatus.PAID);
		assertThat(stock()).isEqualByComparingTo("9");
		KotResponse ticket = printedTicket(PrintJobStatus.PRINTED);
		assertThat(printer.printsOf("KOT: %04d".formatted(ticket.id()))).isEqualTo(1);
		Long number = billing.ofOrder(orderId).orElseThrow().number();
		await(() -> printer.printsOf("Bill: %06d".formatted(number)) == 1);
		shifts.close(shift, new ShiftCloseRequest(total, null));
	}

	/** Nothing is rolled back by the test itself, so this proves that the service undoes the ticket and the stock. */
	@Test
	void aRefusedPaymentAlsoUndoesTheTicket() {
		setStock(10);
		BigDecimal total = orders.get(orderId).total();
		PaymentRequest request = new PaymentRequest(UUID.randomUUID(), PaymentMethod.CASH, total, total, null, true);

		assertThatThrownBy(() -> billing.pay(orderId, request)).hasMessageContaining("Open a shift");
		assertThat(stock()).isEqualByComparingTo("10");
		assertThat(kots.ofOrder(orderId)).isEmpty();
		assertThat(orders.get(orderId).status()).isEqualTo(OrderStatus.DRAFT);
	}

	private KotResponse printedTicket(PrintJobStatus expected) throws InterruptedException {
		await(() -> kots.ofOrder(orderId).getFirst().lastPrint().status() == expected);
		return kots.ofOrder(orderId).getFirst();
	}

	private static void await(BooleanSupplier condition) throws InterruptedException {
		for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
			Thread.sleep(50);
		}
		assertThat(condition.getAsBoolean()).isTrue();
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
