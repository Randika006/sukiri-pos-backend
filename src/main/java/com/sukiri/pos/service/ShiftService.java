package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.CashMovementRequest;
import com.sukiri.pos.dto.request.ShiftCloseRequest;
import com.sukiri.pos.dto.request.ShiftOpenRequest;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.dto.response.PrintJobResponse;
import com.sukiri.pos.dto.response.ShiftResponse;
import com.sukiri.pos.dto.response.ShiftSummaryResponse;
import java.util.Optional;
import org.springframework.data.domain.Pageable;

/** Cashiers can use only their own shifts. Admins can use every shift. */
public interface ShiftService {

	/** The logged-in user's shift that is not closed yet, if any */
	Optional<ShiftResponse> current();

	ShiftResponse get(Long id);

	PageResponse<ShiftSummaryResponse> list(Pageable page);

	ShiftResponse open(ShiftOpenRequest request);

	ShiftResponse addMovement(Long id, CashMovementRequest request);

	/** Saves the count, and closes the shift once any difference has a reason. */
	ShiftResponse close(Long id, ShiftCloseRequest request);

	PrintJobResponse reprintReport(Long id);

}
