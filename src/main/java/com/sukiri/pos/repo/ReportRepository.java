package com.sukiri.pos.repo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Totals read straight from the orders, so a report can never fall out of step with them. Both dates are included. */
@Repository
public class ReportRepository {

	/** Paid orders that were not voided (REP-09) */
	private static final String SALES = " o.status = 'PAID' AND o.business_date BETWEEN :from AND :to ";

	private final JdbcClient jdbc;

	ReportRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** The sales of one hour of one day */
	public record HourRow(LocalDate saleDay, int saleHour, long orders, BigDecimal grossSales, BigDecimal revenue,
			BigDecimal foodCost, BigDecimal serviceCharge, BigDecimal vat, BigDecimal cash, BigDecimal card) {
	}

	public record ItemRow(Long itemId, String name, long quantity, BigDecimal revenue, BigDecimal foodCost) {
	}

	/** @param amount the refunds due for voided orders, and zero for cancelled lines */
	public record LossRow(long number, BigDecimal amount, BigDecimal foodCost) {
	}

	/** @param offset of local time, because times are stored in UTC */
	public List<HourRow> salesByHour(LocalDate from, LocalDate to, ZoneOffset offset) {
		return jdbc.sql("""
				SELECT o.business_date AS sale_day,
				       HOUR(TIMESTAMPADD(SECOND, :offset, o.paid_at)) AS sale_hour,
				       COUNT(*) AS orders,
				       SUM(o.gross_sales) AS gross_sales,
				       SUM(o.net_subtotal) AS revenue,
				       SUM(o.food_cost) AS food_cost,
				       SUM(o.service_charge) AS service_charge,
				       SUM(o.vat) AS vat,
				       SUM(IF(p.method = 'CASH', p.amount, 0)) AS cash,
				       SUM(IF(p.method = 'CARD', p.amount, 0)) AS card
				FROM orders o JOIN payment p ON p.order_id = o.id
				WHERE""" + SALES + "GROUP BY sale_day, sale_hour ORDER BY sale_day, sale_hour")
			.param("offset", offset.getTotalSeconds())
			.param("from", from)
			.param("to", to)
			.query(HourRow.class)
			.list();
	}

	/** Best sellers first. An item that was renamed is one item, under its name of today. */
	public List<ItemRow> salesByItem(LocalDate from, LocalDate to) {
		return jdbc.sql("""
				SELECT i.id AS item_id, i.name, SUM(l.quantity) AS quantity, SUM(l.net_amount) AS revenue,
				       SUM(l.food_cost) AS food_cost
				FROM orders o JOIN order_line l ON l.order_id = o.id JOIN item i ON i.id = l.item_id
				WHERE l.status = 'SENT' AND""" + SALES + "GROUP BY i.id, i.name ORDER BY revenue DESC, i.name, i.id")
			.param("from", from)
			.param("to", to)
			.query(ItemRow.class)
			.list();
	}

	/** By the day of the void. Lines cancelled before it are not part of the order's food cost. */
	public LossRow voidedOrders(LocalDate from, LocalDate to) {
		return jdbc.sql("""
				SELECT COUNT(*) AS number, COALESCE(SUM(v.refund_amount), 0) AS amount,
				       COALESCE(SUM(o.food_cost), 0) AS food_cost
				FROM order_void v JOIN orders o ON o.id = v.order_id
				WHERE v.business_date BETWEEN :from AND :to""")
			.param("from", from)
			.param("to", to)
			.query(LossRow.class)
			.single();
	}

	/** Lines the kitchen already had, by the day they were cancelled */
	public LossRow cancelledLines(LocalDate from, LocalDate to) {
		return jdbc.sql("""
				SELECT COUNT(*) AS number, 0 AS amount, COALESCE(SUM(food_cost), 0) AS food_cost
				FROM order_line
				WHERE status = 'CANCELLED' AND cancelled_business_date BETWEEN :from AND :to""")
			.param("from", from)
			.param("to", to)
			.query(LossRow.class)
			.single();
	}

	/** VAT on deliveries that the business can claim back (REP-13) */
	public BigDecimal reclaimableVat(LocalDate from, LocalDate to) {
		return jdbc.sql("""
				SELECT COALESCE(SUM(vat_paid), 0) FROM delivery
				WHERE vat_reclaimable = TRUE AND business_date BETWEEN :from AND :to""")
			.param("from", from)
			.param("to", to)
			.query(BigDecimal.class)
			.single();
	}

}
