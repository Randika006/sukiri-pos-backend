package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.RevenueReportRequest;
import com.sukiri.pos.dto.response.DayEndResponse;
import com.sukiri.pos.dto.response.PrintJobResponse;
import com.sukiri.pos.dto.response.RevenueReportResponse;
import java.time.LocalDate;

public interface ReportService {

	RevenueReportResponse revenue(RevenueReportRequest request);

	DayEndResponse dayEnd(LocalDate date);

	PrintJobResponse printDayEnd(LocalDate date);

}
