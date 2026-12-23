package com.sukiri.pos.dto.request;

import com.sukiri.pos.service.calculation.ReportPeriod;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/** @param date any day of the wanted period */
public record RevenueReportRequest(@NotNull ReportPeriod period, @NotNull LocalDate date) {
}
