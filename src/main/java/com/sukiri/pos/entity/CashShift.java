package com.sukiri.pos.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** The time one user is responsible for a cash drawer. A closed shift never changes (SHF-07). */
@Entity
public class CashShift extends EditableEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	private User user;

	private BigDecimal openingFloat;

	private Instant openedAt;

	/** The day the shift was opened */
	private LocalDate businessDate;

	/** Null until the drawer was counted */
	private BigDecimal countedCash;

	/** Worked out only once the count is saved (SHF-05) */
	private BigDecimal expectedCash;

	private String differenceReason;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "closed_by")
	private User closedBy;

	private Instant closedAt;

	protected CashShift() {
	}

	public CashShift(User user, BigDecimal openingFloat, Instant openedAt, LocalDate businessDate) {
		this.user = user;
		this.openingFloat = openingFloat;
		this.openedAt = openedAt;
		this.businessDate = businessDate;
	}

	public ShiftStatus getStatus() {
		if (closedAt != null) {
			return ShiftStatus.CLOSED;
		}
		return countedCash == null ? ShiftStatus.OPEN : ShiftStatus.COUNTED;
	}

	public void count(BigDecimal counted, BigDecimal expected) {
		countedCash = counted;
		expectedCash = expected;
	}

	/** @return above zero when there is too much cash, below when some is missing, or null before the count */
	public BigDecimal getDifference() {
		return countedCash == null ? null : countedCash.subtract(expectedCash);
	}

	/** @param reason null only when there is no difference */
	public void close(String reason, User by, Instant at) {
		differenceReason = reason;
		closedBy = by;
		closedAt = at;
	}

	public User getUser() {
		return user;
	}

	public BigDecimal getOpeningFloat() {
		return openingFloat;
	}

	public Instant getOpenedAt() {
		return openedAt;
	}

	public LocalDate getBusinessDate() {
		return businessDate;
	}

	public BigDecimal getCountedCash() {
		return countedCash;
	}

	public BigDecimal getExpectedCash() {
		return expectedCash;
	}

	public String getDifferenceReason() {
		return differenceReason;
	}

	public User getClosedBy() {
		return closedBy;
	}

	public Instant getClosedAt() {
		return closedAt;
	}

}
