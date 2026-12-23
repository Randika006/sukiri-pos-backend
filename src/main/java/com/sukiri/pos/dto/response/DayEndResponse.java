package com.sukiri.pos.dto.response;

import java.util.List;

/**
 * @param shifts all shifts opened on that day
 * @param openShifts how many of them are not closed yet, so the figures may still change (REP-17)
 */
public record DayEndResponse(RevenueReportResponse report, List<ShiftSummaryResponse> shifts, long openShifts) {
}
