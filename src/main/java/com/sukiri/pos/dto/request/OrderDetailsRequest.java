package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Replaces both details. Leaving one out clears it.
 * @param before both as the till showed them, compared as in {@link OrderLineUpdateRequest}
 */
public record OrderDetailsRequest(@Size(max = 20) @Pattern(regexp = RequestText.PRINTABLE,
		message = RequestText.PRINTABLE_MESSAGE) String tableRef, Long customerId, Before before) {

	public OrderDetailsRequest {
		tableRef = RequestText.trimToNull(tableRef);
	}

	public record Before(String tableRef, Long customerId) {
	}

}
