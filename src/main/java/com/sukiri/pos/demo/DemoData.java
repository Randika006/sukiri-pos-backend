package com.sukiri.pos.demo;

import com.sukiri.pos.config.AppProperties;
import com.sukiri.pos.config.PrintingProperties;
import com.sukiri.pos.demo.DemoMenu.Dish;
import com.sukiri.pos.demo.DemoMenu.Stock;
import com.sukiri.pos.dto.request.AdjustmentRequest;
import com.sukiri.pos.dto.request.CashMovementRequest;
import com.sukiri.pos.dto.request.CategoryCreateRequest;
import com.sukiri.pos.dto.request.CustomerCreateRequest;
import com.sukiri.pos.dto.request.DeliveryRequest;
import com.sukiri.pos.dto.request.DiscountRequest;
import com.sukiri.pos.dto.request.IngredientCreateRequest;
import com.sukiri.pos.dto.request.ItemCreateRequest;
import com.sukiri.pos.dto.request.KotSendRequest;
import com.sukiri.pos.dto.request.LineCancelRequest;
import com.sukiri.pos.dto.request.OrderCreateRequest;
import com.sukiri.pos.dto.request.OrderVoidRequest;
import com.sukiri.pos.dto.request.PaymentRequest;
import com.sukiri.pos.dto.request.RecipeRequest;
import com.sukiri.pos.dto.request.SettingsUpdateRequest;
import com.sukiri.pos.dto.request.ShiftCloseRequest;
import com.sukiri.pos.dto.request.ShiftOpenRequest;
import com.sukiri.pos.dto.request.TaxInvoiceRequest;
import com.sukiri.pos.dto.request.UserCreateRequest;
import com.sukiri.pos.dto.request.WastageRequest;
import com.sukiri.pos.dto.response.CustomerResponse;
import com.sukiri.pos.dto.response.ItemResponse;
import com.sukiri.pos.dto.response.OrderResponse;
import com.sukiri.pos.dto.response.SettingsResponse;
import com.sukiri.pos.dto.response.ShiftResponse;
import com.sukiri.pos.entity.CashMovementType;
import com.sukiri.pos.entity.DiscountType;
import com.sukiri.pos.entity.OrderType;
import com.sukiri.pos.entity.PaymentMethod;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.ShiftStatus;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.repo.ItemRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.BillingService;
import com.sukiri.pos.service.CategoryService;
import com.sukiri.pos.service.CustomerService;
import com.sukiri.pos.service.IngredientService;
import com.sukiri.pos.service.ItemImageService;
import com.sukiri.pos.service.ItemService;
import com.sukiri.pos.service.KotService;
import com.sukiri.pos.service.OrderService;
import com.sukiri.pos.service.RecipeService;
import com.sukiri.pos.service.SettingsService;
import com.sukiri.pos.service.ShiftService;
import com.sukiri.pos.service.StockService;
import com.sukiri.pos.service.TaxInvoiceService;
import com.sukiri.pos.service.UserService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Fills an empty demo database with a menu, stock and past sales. It uses the same services as the tills, with the clock
 * set back, so every figure follows the real rules. The result is the same each time. Today is left without sales.
 */
@Component
@Profile(DemoConfig.PROFILE)
class DemoData implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DemoData.class);

	private static final BigDecimal FLOAT = new BigDecimal("5000.00");

	private static final BigDecimal VAT = new BigDecimal("0.18");

	/** What the last stock count finds: two ingredients low and one used up */
	private static final Map<String, Integer> LAST_COUNT = Map.of("Prawns", 1500, "Eggs", 48, "Cheese", 0);

	private static final String DEVICE = "demo";

	private final DemoClock clock;

	private final AppProperties.BootstrapAdmin firstAdmin;

	private final PrintingProperties printing;

	private final boolean seedOnStart;

	private final int days;

	private final UserRepository users;

	private final ItemRepository items;

	private final UserService userService;

	private final CategoryService categories;

	private final IngredientService ingredients;

	private final StockService stock;

	private final ItemService itemService;

	private final ItemImageService photos;

	private final RecipeService recipes;

	private final CustomerService customers;

	private final SettingsService settings;

	private final ShiftService shifts;

	private final OrderService orders;

	private final KotService kots;

	private final BillingService billing;

	private final TaxInvoiceService taxInvoices;

	private final Random random = new Random(26);

	private final Map<String, Long> ingredientIds = new HashMap<>();

	private final Map<String, Long> dishIds = new HashMap<>();

	private final List<CustomerResponse> regulars = new ArrayList<>();

	private CustomerResponse company;

	DemoData(DemoClock clock, AppProperties properties, PrintingProperties printing,
			@Value("${app.demo.seed-on-start}") boolean seedOnStart, @Value("${app.demo.days}") int days,
			UserRepository users, ItemRepository items, UserService userService, CategoryService categories,
			IngredientService ingredients, StockService stock, ItemService itemService, ItemImageService photos,
			RecipeService recipes, CustomerService customers, SettingsService settings, ShiftService shifts,
			OrderService orders, KotService kots, BillingService billing, TaxInvoiceService taxInvoices) {
		this.clock = clock;
		this.firstAdmin = properties.bootstrapAdmin();
		this.printing = printing;
		this.seedOnStart = seedOnStart;
		this.days = days;
		this.users = users;
		this.items = items;
		this.userService = userService;
		this.categories = categories;
		this.ingredients = ingredients;
		this.stock = stock;
		this.itemService = itemService;
		this.photos = photos;
		this.recipes = recipes;
		this.customers = customers;
		this.settings = settings;
		this.shifts = shifts;
		this.orders = orders;
		this.kots = kots;
		this.billing = billing;
		this.taxInvoices = taxInvoices;
	}

	@Override
	public void run(ApplicationArguments arguments) {
		if (!seedOnStart || items.count() > 0) {
			return;
		}
		if (printing.mode() == PrintingProperties.Mode.NETWORK) {
			throw new IllegalStateException(
					"Adding sample sales would print hundreds of tickets. Start once without PRINTER_MODE=NETWORK.");
		}
		if (!StringUtils.hasText(firstAdmin.password())) {
			throw new IllegalStateException("Set BOOTSTRAP_ADMIN_PASSWORD. The sample cashiers start with it too.");
		}
		log.info("Adding {} days of sample sales. This can take a minute.", days);
		User admin = users.findAll().stream().filter(user -> user.getRole() == Role.ADMIN).findFirst().orElseThrow();
		seed(admin, firstAdmin.password());
		log.info("The sample data is ready. The cashiers are nimal and kamala. Their first password is the one of admin.");
	}

	/** @param password temporary, so each cashier must replace it at the first login */
	void seed(User admin, String password) {
		LocalDate today = LocalDate.now(clock);
		try {
			LocalDate first = today.minusDays(days);
			at(admin, first, LocalTime.of(8, 0));
			addBusiness();
			addMenu();
			addCustomers();
			User nimal = addCashier("nimal", "Nimal Perera", password);
			User kamala = addCashier("kamala", "Kamala Silva", password);
			for (int number = 0; number < days; number++) {
				LocalDate day = first.plusDays(number);
				boolean weekend = day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
				at(admin, day, LocalTime.of(8, 30));
				receiveDeliveries();
				workShift(nimal, day, LocalTime.of(11, 0), LocalTime.of(15, 50), 4 + random.nextInt(3), number % 3 == 0);
				workShift(kamala, day, LocalTime.of(16, 0), LocalTime.of(22, 20), 6 + random.nextInt(3) + (weekend ? 2 : 0),
						false);
				if (number % 5 == 2) {
					voidAnOrder(kamala, admin, day);
				}
				if (number % 7 == 3) {
					at(admin, day, LocalTime.of(22, 50));
					stock.recordWastage(ingredientIds.get("Mixed vegetables"),
							new WastageRequest(UUID.randomUUID(), new BigDecimal("600"), "Spoiled"));
				}
			}
			LocalDate yesterday = today.minusDays(1);
			sellToCompany(kamala, yesterday);
			at(admin, yesterday, LocalTime.of(23, 0));
			LAST_COUNT.forEach(this::countStock);
		}
		finally {
			clock.useRealTime();
			SecurityContextHolder.clearContext();
		}
	}

	private void at(User user, LocalDate day, LocalTime time) {
		clock.set(day.atTime(time).atZone(clock.getZone()).toInstant());
		SecurityContextHolder.getContext().setAuthentication(CurrentUser.authenticationOf(user));
	}

	private void addBusiness() {
		SettingsResponse now = settings.get();
		settings.update(new SettingsUpdateRequest(now.businessName(), "12 Temple Road\nKandy", "081 000 0000",
				now.receiptFooter(), "123456789", now.serviceChargeRate(), now.serviceChargeOnDineIn(),
				now.serviceChargeOnTakeaway(), now.vatRegistered(), now.vatRate(), now.pricesIncludeServiceCharge(),
				now.pricesIncludeVat(), now.cashierDiscountLimit(), now.ssclRegistered(), now.ssclRate(),
				now.ssclLiableShare(), now.version()));
	}

	private void addMenu() {
		for (Stock each : DemoMenu.STOCK) {
			ingredientIds.put(each.name(), ingredients
				.create(new IngredientCreateRequest(each.name(), each.unit(), BigDecimal.valueOf(each.lowLevel())))
				.id());
		}
		Map<String, Long> categoryIds = new HashMap<>();
		for (Dish dish : DemoMenu.DISHES) {
			Long categoryId = categoryIds.computeIfAbsent(dish.category(),
					name -> categories.create(new CategoryCreateRequest(name, categoryIds.size())).id());
			ItemResponse item = itemService
				.create(new ItemCreateRequest(dish.name(), categoryId, new BigDecimal(dish.price()), null));
			dishIds.put(dish.name(), item.id());
			recipes.replace(item.id(), new RecipeRequest(item.version(),
					dish.recipe()
						.entrySet()
						.stream()
						.map(line -> new RecipeRequest.Line(ingredientIds.get(line.getKey()),
								BigDecimal.valueOf(line.getValue())))
						.toList()));
			photos.replace(item.id(), photoOf(dish));
		}
	}

	/** Generated pictures, so nobody else's photos are used. "Egg Roll" is in egg-roll.jpg. */
	private static byte[] photoOf(Dish dish) {
		String file = dish.name().toLowerCase(Locale.ROOT).replace(' ', '-') + ".jpg";
		try {
			return new ClassPathResource("demo/photos/" + file).getContentAsByteArray();
		}
		catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}

	/** Made-up people, with numbers that nobody has */
	private void addCustomers() {
		regulars.add(addCustomer("Saman Fernando", "077 000 0001", null, null));
		regulars.add(addCustomer("Dilani Jayasuriya", "071 000 0002", null, null));
		regulars.add(addCustomer("Ravi Kumar", "076 000 0003", null, null));
		company = addCustomer("Lanka Traders (Pvt) Ltd", "011 000 0004", "45 Galle Road, Colombo 03", "987654321");
	}

	private CustomerResponse addCustomer(String name, String phone, String address, String tin) {
		return customers.create(new CustomerCreateRequest(name, phone, null, address, tin, null));
	}

	private User addCashier(String username, String fullName, String password) {
		return users.findById(userService.create(new UserCreateRequest(username, fullName, Role.CASHIER, password)).id())
			.orElseThrow();
	}

	/** Always at the same price, so that food costs stay as in the spec. */
	private void receiveDeliveries() {
		for (Stock each : DemoMenu.STOCK) {
			Long id = ingredientIds.get(each.name());
			if (ingredients.get(id).quantity().compareTo(BigDecimal.valueOf(2L * each.lowLevel())) < 0) {
				BigDecimal cost = new BigDecimal(each.unitCost()).multiply(BigDecimal.valueOf(each.delivery())).setScale(2);
				BigDecimal vat = each.vat() ? cost.multiply(VAT).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
				stock.receive(id,
						new DeliveryRequest(UUID.randomUUID(), BigDecimal.valueOf(each.delivery()), cost, vat, null));
			}
		}
	}

	private void workShift(User cashier, LocalDate day, LocalTime from, LocalTime to, int sales, boolean buysGas) {
		at(cashier, day, from);
		ShiftResponse shift = shifts.open(new ShiftOpenRequest(FLOAT));
		BigDecimal cash = FLOAT;
		if (buysGas) {
			shifts.addMovement(shift.id(), new CashMovementRequest(UUID.randomUUID(), CashMovementType.OUT,
					new BigDecimal("1500"), "Cooking gas"));
			cash = cash.subtract(new BigDecimal("1500"));
		}
		int minutes = (to.toSecondOfDay() - from.toSecondOfDay()) / 60 / sales;
		for (int number = 0; number < sales; number++) {
			LocalTime start = from.plusMinutes((long) number * minutes + 1 + random.nextInt(4));
			PaymentMethod method = random.nextInt(10) < 6 ? PaymentMethod.CASH : PaymentMethod.CARD;
			OrderResponse paid = sell(cashier, day, start, method, null, chooseDishes());
			cash = method == PaymentMethod.CASH ? cash.add(paid.total()) : cash;
		}
		at(cashier, day, to);
		closeShift(shift.id(), random.nextInt(6) == 0 ? cash.subtract(BigDecimal.valueOf(20 + random.nextInt(100))) : cash);
	}

	private void closeShift(Long id, BigDecimal counted) {
		if (shifts.close(id, new ShiftCloseRequest(counted, null)).status() != ShiftStatus.CLOSED) {
			shifts.close(id, new ShiftCloseRequest(null, "Wrong change given"));
		}
	}

	private OrderResponse sell(User cashier, LocalDate day, LocalTime start, PaymentMethod method, CustomerResponse buyer,
			List<OrderCreateRequest.Line> lines) {
		at(cashier, day, start);
		boolean dineIn = random.nextInt(10) < 7;
		CustomerResponse customer = buyer == null && random.nextInt(4) == 0
				? regulars.get(random.nextInt(regulars.size())) : buyer;
		OrderResponse order = orders.create(new OrderCreateRequest(UUID.randomUUID(),
				dineIn ? OrderType.DINE_IN : OrderType.TAKEAWAY, dineIn ? String.valueOf(1 + random.nextInt(12)) : null,
				customer == null ? null : customer.id(), lines));
		Long id = order.id();
		if (random.nextInt(8) == 0) {
			orders.discountOrder(id, new DiscountRequest(DiscountType.PERCENT, new BigDecimal("5"), "Regular customer", null),
					DEVICE);
		}
		at(cashier, day, start.plusMinutes(2));
		order = kots.send(id, new KotSendRequest(UUID.randomUUID()));
		at(cashier, day, start.plusMinutes(dineIn ? 28 : 15));
		BigDecimal total = order.total();
		boolean cash = method == PaymentMethod.CASH;
		return billing.pay(id, new PaymentRequest(UUID.randomUUID(), method, total, cash ? nextHundred(total) : null,
				cash ? null : "SLIP " + (1000 + random.nextInt(9000))));
	}

	/** One to three different dishes, the popular ones more often */
	private List<OrderCreateRequest.Line> chooseDishes() {
		Map<String, Integer> chosen = new HashMap<>();
		int count = 1 + random.nextInt(3);
		while (chosen.size() < count) {
			int pick = random.nextInt(DemoMenu.DISHES.stream().mapToInt(Dish::popularity).sum());
			for (Dish dish : DemoMenu.DISHES) {
				pick -= dish.popularity();
				if (pick < 0) {
					chosen.putIfAbsent(dish.name(), 1 + random.nextInt(2));
					break;
				}
			}
		}
		return DemoMenu.DISHES.stream()
			.filter(dish -> chosen.containsKey(dish.name()))
			.map(dish -> line(dish.name(), chosen.get(dish.name())))
			.toList();
	}

	private OrderCreateRequest.Line line(String dish, int quantity) {
		return new OrderCreateRequest.Line(dishIds.get(dish), quantity, null);
	}

	private static BigDecimal nextHundred(BigDecimal total) {
		return total.divide(new BigDecimal("100"), 0, RoundingMode.CEILING).multiply(new BigDecimal("100"));
	}

	/** The kitchen loses one cancelled dish, then the admin voids the whole order. A card refund needs no cash. */
	private void voidAnOrder(User cashier, User admin, LocalDate day) {
		at(cashier, day, LocalTime.of(22, 25));
		ShiftResponse shift = shifts.open(new ShiftOpenRequest(BigDecimal.ZERO));
		OrderResponse order = orders.create(new OrderCreateRequest(UUID.randomUUID(), OrderType.DINE_IN, "3", null,
				List.of(line("Egg Kottu", 1), line("Chicken Noodles", 1))));
		order = kots.send(order.id(), new KotSendRequest(UUID.randomUUID()));
		at(admin, day, LocalTime.of(22, 30));
		order = kots.cancelLine(order.id(), order.lines().getFirst().id(),
				new LineCancelRequest("Customer changed their mind", null), DEVICE);
		at(cashier, day, LocalTime.of(22, 35));
		billing.pay(order.id(), new PaymentRequest(UUID.randomUUID(), PaymentMethod.CARD, order.total(), null, "SLIP 0001"));
		closeShift(shift.id(), BigDecimal.ZERO);
		at(admin, day, LocalTime.of(22, 40));
		ShiftResponse adminShift = shifts.open(new ShiftOpenRequest(BigDecimal.ZERO));
		billing.voidOrder(order.id(), new OrderVoidRequest(UUID.randomUUID(), "Charged to the wrong card", null), DEVICE);
		closeShift(adminShift.id(), BigDecimal.ZERO);
	}

	private void sellToCompany(User cashier, LocalDate day) {
		at(cashier, day, LocalTime.of(22, 25));
		ShiftResponse shift = shifts.open(new ShiftOpenRequest(BigDecimal.ZERO));
		OrderResponse paid = sell(cashier, day, LocalTime.of(22, 26), PaymentMethod.CARD, company,
				List.of(line("Rice and Chicken Curry", 4), line("Bottled Water", 4)));
		taxInvoices.issue(paid.id(),
				new TaxInvoiceRequest(company.tin(), company.name(), company.address(), false));
		closeShift(shift.id(), BigDecimal.ZERO);
	}

	private void countStock(String name, int counted) {
		Long id = ingredientIds.get(name);
		BigDecimal change = BigDecimal.valueOf(counted).subtract(ingredients.get(id).quantity());
		if (change.signum() != 0) {
			stock.adjust(id, new AdjustmentRequest(UUID.randomUUID(), change, "Stock count"));
		}
	}

}
