package com.sukiri.pos.service.calculation;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** What one revenue report covers (REP-04) */
public enum ReportPeriod {

	DAY,
	/** Monday to Sunday */
	WEEK,
	/** A calendar month */
	MONTH;

	public LocalDate firstDay(LocalDate date) {
		return switch (this) {
			case DAY -> date;
			case WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
			case MONTH -> date.withDayOfMonth(1);
		};
	}

	public LocalDate lastDay(LocalDate date) {
		return switch (this) {
			case DAY -> date;
			case WEEK -> date.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
			case MONTH -> date.with(TemporalAdjusters.lastDayOfMonth());
		};
	}

}
