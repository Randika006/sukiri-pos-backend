package com.sukiri.pos.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.sukiri.pos.TestUsers;
import com.sukiri.pos.dto.request.RevenueReportRequest;
import com.sukiri.pos.dto.response.DayEndResponse;
import com.sukiri.pos.dto.response.LowStockResponse;
import com.sukiri.pos.dto.response.RevenueReportResponse;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.service.IngredientService;
import com.sukiri.pos.service.RecipeService;
import com.sukiri.pos.service.ReportService;
import com.sukiri.pos.service.calculation.ReportPeriod;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Adds only a few days, and rolls them back. Other tests leave orders behind, so only what was added is checked. */
@SpringBootTest(properties = { "app.demo.seed-on-start=false", "app.demo.days=4" })
@ActiveProfiles({ "demo", "test" })
@Transactional
class DemoDataTests {

	@Autowired
	private DemoData demo;

	@Autowired
	private UserRepository users;

	@Autowired
	private ReportService reports;

	@Autowired
	private IngredientService ingredients;

	@Autowired
	private RecipeService recipes;

	@Autowired
	private Clock clock;

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void addsPastSalesAndLeavesTodayForTheDemonstration() {
		LocalDate today = LocalDate.now(clock);
		long ordersToday = ordersOn(today);
		long ordersYesterday = ordersOn(today.minusDays(1));
		long openShifts = reports.dayEnd(today.minusDays(1)).openShifts();
		long voids = reports.dayEnd(today.minusDays(2)).report().losses().voidedOrders();
		int photosBefore = itemsWithPhoto();
		User admin = users.saveAndFlush(TestUsers.create("Demo Admin", Role.ADMIN));
		demo.seed(admin, "a-temporary-one");
		users.flush();

		assertThat(ordersOn(today)).isEqualTo(ordersToday);
		DayEndResponse yesterday = reports.dayEnd(today.minusDays(1));
		RevenueReportResponse report = yesterday.report();
		assertThat(yesterday.openShifts()).isEqualTo(openShifts);
		assertThat(report.sales().orders() - ordersYesterday).isGreaterThanOrEqualTo(11);
		assertThat(report.sales().marginPercent()).isBetween(new BigDecimal("40"), new BigDecimal("75"));
		assertThat(report.collected().total()).isEqualByComparingTo(
				report.sales().revenue().add(report.collected().serviceCharge()).add(report.collected().vat()));
		assertThat(reports.dayEnd(today.minusDays(2)).report().losses().voidedOrders()).isEqualTo(voids + 1);

		assertThat(ingredients.lowStock()).extracting(LowStockResponse::name)
			.contains("Prawns", "Eggs")
			.first()
			.isEqualTo("Cheese");
		assertThat(ingredients.lowStock()).extracting(LowStockResponse::name)
			.doesNotContain("Chicken", "Basmati rice", "Water bottles");
		assertThat(foodCostOf("Chicken Kottu")).isEqualTo("450.00");
		assertThat(foodCostOf("Seafood Fried Rice")).isEqualTo("600.00");
		assertThat(itemsWithPhoto() - photosBefore).isEqualTo(DemoMenu.DISHES.size());
		assertThat(jdbc.queryForObject("SELECT must_change_password FROM users WHERE username = 'nimal'", Boolean.class))
			.isTrue();
	}

	private long ordersOn(LocalDate day) {
		return reports.revenue(new RevenueReportRequest(ReportPeriod.DAY, day)).sales().orders();
	}

	private int itemsWithPhoto() {
		return jdbc.queryForObject("SELECT COUNT(*) FROM item i JOIN item_image p ON p.id = i.image_id WHERE i.active",
				Integer.class);
	}

	private String foodCostOf(String dish) {
		Long id = jdbc.queryForObject("SELECT id FROM item WHERE name = ? AND active", Long.class, dish);
		return recipes.get(id).estimatedFoodCost().toPlainString();
	}

}
