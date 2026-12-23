package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.KotMapper;
import com.sukiri.pos.dto.mapper.ShiftMapper;
import com.sukiri.pos.dto.request.CashMovementRequest;
import com.sukiri.pos.dto.request.ShiftCloseRequest;
import com.sukiri.pos.dto.request.ShiftOpenRequest;
import com.sukiri.pos.dto.response.PageResponse;
import com.sukiri.pos.dto.response.PrintJobResponse;
import com.sukiri.pos.dto.response.ShiftResponse;
import com.sukiri.pos.dto.response.ShiftSummaryResponse;
import com.sukiri.pos.entity.CashMovement;
import com.sukiri.pos.entity.CashMovementType;
import com.sukiri.pos.entity.CashShift;
import com.sukiri.pos.entity.PaymentMethod;
import com.sukiri.pos.entity.PrintJob;
import com.sukiri.pos.entity.ShiftStatus;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.repo.CashMovementRepository;
import com.sukiri.pos.repo.CashShiftRepository;
import com.sukiri.pos.repo.PaymentRepository;
import com.sukiri.pos.repo.PrintJobRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.service.ShiftService;
import com.sukiri.pos.service.calculation.DrawerCash;
import com.sukiri.pos.service.printing.PrintQueue;
import com.sukiri.pos.service.printing.ShiftReportLayout;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class ShiftServiceImpl implements ShiftService {

	private final CashShiftRepository shifts;

	private final CashMovementRepository movements;

	private final PaymentRepository payments;

	private final PrintJobRepository printJobs;

	private final PrintQueue printQueue;

	private final ShiftReportLayout layout;

	private final UserRepository users;

	private final Clock clock;

	ShiftServiceImpl(CashShiftRepository shifts, CashMovementRepository movements, PaymentRepository payments,
			PrintJobRepository printJobs, PrintQueue printQueue, ShiftReportLayout layout, UserRepository users, Clock clock) {
		this.shifts = shifts;
		this.movements = movements;
		this.payments = payments;
		this.printJobs = printJobs;
		this.printQueue = printQueue;
		this.layout = layout;
		this.users = users;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<ShiftResponse> current() {
		return shifts.findCurrentOf(CurrentUser.get().id()).map(this::toResponse);
	}

	@Override
	@Transactional(readOnly = true)
	public ShiftResponse get(Long id) {
		return toResponse(checkAccess(shifts.findById(id)));
	}

	@Override
	@Transactional(readOnly = true)
	public PageResponse<ShiftSummaryResponse> list(Pageable page) {
		LocalDate today = LocalDate.now(clock);
		return PageResponse.of(shifts.findAllInOrder(page), shift -> ShiftMapper.toSummary(shift, today));
	}

	/** Two requests at the same moment are stopped by the unique index. */
	@Override
	public ShiftResponse open(ShiftOpenRequest request) {
		if (shifts.findCurrentOf(CurrentUser.get().id()).isPresent()) {
			throw new ApiException(ErrorCode.SHIFT_ALREADY_OPEN, "You already have an open shift. Close it first.");
		}
		return toResponse(shifts.saveAndFlush(new CashShift(currentUser(), request.openingFloat().setScale(2),
				clock.instant(), LocalDate.now(clock))));
	}

	@Override
	public ShiftResponse addMovement(Long id, CashMovementRequest request) {
		CashShift shift = lock(id);
		Optional<CashMovement> earlier = movements.findByRequestKey(request.requestKey());
		if (earlier.isPresent()) {
			if (!earlier.get().getShift().getId().equals(id)) {
				throw new InvalidFieldException("requestKey", "This key was already used for a different shift.");
			}
			return toResponse(shift);
		}
		if (shift.getStatus() != ShiftStatus.OPEN) {
			throw new ApiException(ErrorCode.SHIFT_NOT_OPEN,
					"The drawer of this shift was already counted, so nothing more can be recorded.");
		}
		// The message must not say how much there should be (SHF-05).
		if (request.type() == CashMovementType.OUT && request.amount().compareTo(cashOf(shift).expected()) > 0) {
			throw new InvalidFieldException("amount", "The drawer should not hold this much cash. Check the amount.");
		}
		movements.saveAndFlush(new CashMovement(shift, request.type(), request.amount().setScale(2), request.reason(),
				request.requestKey(), currentUser(), clock.instant()));
		return toResponse(shift);
	}

	@Override
	public ShiftResponse close(Long id, ShiftCloseRequest request) {
		CashShift shift = lock(id);
		if (shift.getStatus() == ShiftStatus.CLOSED) {
			return toResponse(shift);
		}
		if (shift.getStatus() == ShiftStatus.OPEN) {
			if (request.countedCash() == null) {
				throw new InvalidFieldException("countedCash", "Count the drawer and enter the total.");
			}
			shift.count(request.countedCash().setScale(2), cashOf(shift).expected());
			if (shift.getDifference().signum() == 0) {
				finish(shift, null);
			}
		}
		else {
			boolean sameCount = request.countedCash() == null
					|| request.countedCash().compareTo(shift.getCountedCash()) == 0;
			if (!sameCount) {
				throw new InvalidFieldException("countedCash", "The count is already saved and cannot change.");
			}
			// The count sent again, as after a lost connection, only shows the difference again.
			if (request.reason() != null) {
				finish(shift, request.reason());
			}
			else if (request.countedCash() == null) {
				throw new InvalidFieldException("reason", "Give a reason for the difference.");
			}
		}
		shifts.saveAndFlush(shift);
		return toResponse(shift);
	}

	private void finish(CashShift shift, String reason) {
		shift.close(reason, currentUser(), clock.instant());
		print(shift, false);
	}

	@Override
	public PrintJobResponse reprintReport(Long id) {
		CashShift shift = checkAccess(shifts.findById(id));
		if (shift.getStatus() != ShiftStatus.CLOSED) {
			throw new ApiException(ErrorCode.SHIFT_NOT_OPEN, "The report is printed when the shift is closed.");
		}
		return KotMapper.toResponse(print(shift, true));
	}

	private PrintJob print(CashShift shift, boolean reprint) {
		String report = layout.render(shift, cashOf(shift), movements.findByShiftIdOrderById(shift.getId()), reprint);
		return printQueue.add(PrintJob.ofShift(shift, reprint ? PrintQueue.REPRINT : null, report, currentUser(),
				clock.instant()));
	}

	/** Refunds are zero until orders can be voided. */
	private DrawerCash cashOf(CashShift shift) {
		BigDecimal none = new BigDecimal("0.00");
		return new DrawerCash(shift.getOpeningFloat(),
				payments.total(shift.getId(), PaymentMethod.CASH).setScale(2),
				movements.total(shift.getId(), CashMovementType.IN).setScale(2),
				movements.total(shift.getId(), CashMovementType.OUT).setScale(2), none,
				payments.total(shift.getId(), PaymentMethod.CARD).setScale(2));
	}

	private CashShift lock(Long id) {
		return checkAccess(shifts.findByIdForUpdate(id));
	}

	private static CashShift checkAccess(Optional<CashShift> found) {
		CashShift shift = found.orElseThrow(() -> new NotFoundException("Shift"));
		CurrentUser user = CurrentUser.get();
		if (!user.isAdmin() && !shift.getUser().getId().equals(user.id())) {
			throw new ApiException(ErrorCode.FORBIDDEN, "This is the shift of someone else.");
		}
		return shift;
	}

	private ShiftResponse toResponse(CashShift shift) {
		return ShiftMapper.toResponse(shift, movements.findByShiftIdOrderById(shift.getId()), cashOf(shift),
				printJobs.findFirstByShiftIdOrderByIdDesc(shift.getId()), LocalDate.now(clock));
	}

	private User currentUser() {
		return users.getReferenceById(CurrentUser.get().id());
	}

}
