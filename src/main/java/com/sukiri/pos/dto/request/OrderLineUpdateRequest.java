package com.sukiri.pos.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param approval needed only when a smaller order makes its fixed discount go above the cashier limit */
public record OrderLineUpdateRequest(@NotNull @Min(1) @Max(999) Integer quantity, @Size(max = 100) @Pattern(
		regexp = RequestText.PRINTABLE, message = RequestText.PRINTABLE_MESSAGE) String notes,
		@Valid ApprovalRequest approval) {

	public OrderLineUpdateRequest {
		notes = RequestText.trimToNull(notes);
	}

}
