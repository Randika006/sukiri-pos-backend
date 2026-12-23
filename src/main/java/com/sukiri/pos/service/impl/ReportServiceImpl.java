package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.KotMapper;
import com.sukiri.pos.dto.mapper.ShiftMapper;
import com.sukiri.pos.dto.request.RevenueReportRequest;
import com.sukiri.pos.dto.response.DayEndResponse;
import com.sukiri.pos.dto.response.PrintJobResponse;
import com.sukiri.pos.dto.response.RevenueReportResponse;
import com.sukiri.pos.dto.response.RevenueReportResponse.Collected;
import com.sukiri.pos.dto.response.RevenueReportResponse.ItemSales;
import com.sukiri.pos.dto.response.RevenueReportResponse.Losses;
import com.sukiri.pos.dto.response.RevenueReportResponse.Sales;
import com.sukiri.pos.dto.response.RevenueReportResponse.Slice;
import com.sukiri.pos.dto.response.RevenueReportResponse.SsclGuide;
import com.sukiri.pos.dto.response.RevenueReportResponse.VatGuide;
import com.sukiri.pos.dto.response.SettingsResponse;
import com.sukiri.pos.dto.response.ShiftSummaryResponse;
import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.ShiftStatus;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.repo.CashShiftRepository;
import com.sukiri.pos.repo.ReportRepository;
import com.sukiri.pos.repo.ReportRepository.HourRow;
import com.sukiri.pos.repo.ReportRepository.ItemRow;
import com.sukiri.pos.repo.ReportRepository.LossRow;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.ReportService;
import com.sukiri.pos.service.SettingsService;
import com.sukiri.pos.service.calculation.CostCalculator;
import com.sukiri.pos.service.calculation.ReportPeriod;
import com.sukiri.pos.service.printing.DayEndLayout;
import com.sukiri.pos.service.printing.PrintQueue;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Follows spec sections 9.2 and 12. One transaction reads everything, so the figures of a report always agree. */
@Service
@Transactional(readOnly = true)
class ReportServiceImpl implements ReportService {

	private static final BigDecimal ZERO = new BigDecimal("0.00");

	/** Two percentages are multiplied, so the result is divided by a hundred twice. */
	private static final BigDecimal HUNDRED_SQUARED = new BigDecimal("10000");

	private final ReportRepository reports;

	private final CashShiftRepository shifts;

	private final SettingsService settings;

	private final DayEndLayout layout;

	private final PrintQueue printQueue;

	private final UserRepository users;

	private final Clock clock;

	ReportServiceImpl(ReportRepository reports, CashShiftRepository shifts, SettingsService settings,
			DayEndLayout layout, PrintQueue printQueue, UserRepository users, Clock clock) {
		this.reports = reports;
		this.shifts = shifts;
		this.settings = settings;
		this.layout = layout;
		this.printQueue = printQueue;
		this.users = users;
		this.clock = clock;
	}

	@Override
	public RevenueReportResponse revenue(RevenueReportRequest request) {
		LocalDate today = LocalDate.now(clock);
		if (request.date().isAfter(today)) {
			throw new InvalidFieldException("date", "Choose today or an earlier day.");
		}
		ReportPeriod period = request.period();
		LocalDate from = period.firstDay(request.date());
		LocalDate to = period.lastDay(request.date());
		Instant now = clock.instant();
		ZoneOffset offset = clock.getZone().getRules().getOffset(now);
		List<HourRow> rows = reports.salesByHour(from, to, offset);

		// Every total is a sum of the same rows as the breakdown, so both always agree (REP-10).
		Sales sales = sales(rows);
		Collected collected = new Collected(sum(rows, HourRow::serviceCharge), sum(rows, HourRow::vat),
				sum(rows, HourRow::cash), sum(rows, HourRow::card), sum(rows, HourRow::cash).add(sum(rows, HourRow::card)));
		LocalDate lastShown = to.isAfter(today) ? today : to;
		List<Slice> breakdown = period == ReportPeriod.DAY ? byHour(from, rows) : byDay(from, lastShown, rows);
		List<ItemSales> items = reports.salesByItem(from, to).stream().map(ReportServiceImpl::itemSales).toList();
		BigDecimal reclaimable = reports.reclaimableVat(from, to).setScale(2);
		return new RevenueReportResponse(period, from, to, !today.isAfter(to), sales, collected, breakdown, items,
				losses(from, to), new VatGuide(collected.vat(), reclaimable, collected.vat().subtract(reclaimable)),
				sscl(sales.revenue().add(collected.serviceCharge())));
	}

	private static Sales sales(List<HourRow> rows) {
		long orders = count(rows);
		BigDecimal gross = sum(rows, HourRow::grossSales);
		BigDecimal revenue = sum(rows, HourRow::revenue);
		BigDecimal foodCost = sum(rows, HourRow::foodCost);
		BigDecimal average = orders == 0 ? null
				: revenue.divide(BigDecimal.valueOf(orders), 2, RoundingMode.HALF_UP);
		return new Sales(orders, gross, gross.subtract(revenue), revenue, average, foodCost, revenue.subtract(foodCost),
				CostCalculator.marginPercent(revenue, foodCost));
	}

	/** From the first hour with a sale to the last, with the quiet hours between them */
	private static List<Slice> byHour(LocalDate day, List<HourRow> rows) {
		List<Slice> slices = new ArrayList<>();
		if (!rows.isEmpty()) {
			for (int hour = rows.getFirst().saleHour(); hour <= rows.getLast().saleHour(); hour++) {
				int wanted = hour;
				slices.add(slice(day, hour, rows.stream().filter(row -> row.saleHour() == wanted).toList()));
			}
		}
		return slices;
	}

	private static List<Slice> byDay(LocalDate from, LocalDate to, List<HourRow> rows) {
		return from.datesUntil(to.plusDays(1))
			.map(day -> slice(day, null, rows.stream().filter(row -> row.saleDay().equals(day)).toList()))
			.toList();
	}

	private static Slice slice(LocalDate day, Integer hour, List<HourRow> rows) {
		BigDecimal revenue = sum(rows, HourRow::revenue);
		BigDecimal foodCost = sum(rows, HourRow::foodCost);
		return new Slice(day, hour, count(rows), revenue, foodCost, revenue.subtract(foodCost),
				CostCalculator.marginPercent(revenue, foodCost));
	}

	private static ItemSales itemSales(ItemRow row) {
		return new ItemSales(row.itemId(), row.name(), row.quantity(), row.revenue(), row.foodCost(),
				row.revenue().subtract(row.foodCost()), CostCalculator.marginPercent(row.revenue(), row.foodCost()));
	}

	/** REP-07 */
	private Losses losses(LocalDate from, LocalDate to) {
		LossRow voided = reports.voidedOrders(from, to);
		LossRow cancelled = reports.cancelledLines(from, to);
		return new Losses(voided.number(), voided.amount().setScale(2), voided.foodCost().setScale(2), cancelled.number(),
				cancelled.foodCost().setScale(2), voided.foodCost().add(cancelled.foodCost()).setScale(2));
	}

	/** REP-14 */
	private SsclGuide sscl(BigDecimal turnover) {
		SettingsResponse now = settings.get();
		if (!now.ssclRegistered()) {
			return null;
		}
		return new SsclGuide(turnover, now.ssclLiableShare(), now.ssclRate(),
				turnover.multiply(now.ssclLiableShare())
					.multiply(now.ssclRate())
					.divide(HUNDRED_SQUARED, 2, RoundingMode.HALF_UP));
	}

	private static long count(List<HourRow> rows) {
		return rows.stream().mapToLong(HourRow::orders).sum();
	}

	private static BigDecimal sum(List<HourRow> rows, Function<HourRow, BigDecimal> figure) {
		return rows.stream().map(figure).reduce(ZERO, BigDecimal::add);
	}

	@Override
	public DayEndResponse dayEnd(LocalDate date) {
		RevenueReportResponse report = revenue(new RevenueReportRequest(ReportPeriod.DAY, date));
		LocalDate today = LocalDate.now(clock);
		List<ShiftSummaryResponse> ofDay = shifts.findByBusinessDateOrderById(date)
			.stream()
			.map(shift -> ShiftMapper.toSummary(shift, today))
			.toList();
		return new DayEndResponse(report, ofDay,
				ofDay.stream().filter(shift -> shift.status() != ShiftStatus.CLOSED).count());
	}

	@Override
	@Transactional
	public PrintJobResponse printDayEnd(LocalDate date) {
		Instant now = clock.instant();
		String text = layout.render(settings.get().businessName(), dayEnd(date), now);
		return KotMapper.toResponse(printQueue
			.add(PrintJob.ofDayEnd(text, users.getReferenceById(CurrentUser.get().id()), now)));
	}

}
