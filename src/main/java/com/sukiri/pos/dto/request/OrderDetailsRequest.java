package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Replaces both details. Leaving one out clears it. */
public record OrderDetailsRequest(@Size(max = 20) @Pattern(regexp = RequestText.PRINTABLE,
		message = RequestText.PRINTABLE_MESSAGE) String tableRef, Long customerId) {

	public OrderDetailsRequest {
		tableRef = RequestText.trimToNull(tableRef);
	}

}
