package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Closing takes one step when the count is exact, and two when it is not.
 * @param countedCash sent first; once saved it cannot change
 * @param reason sent second, after the difference was shown (SHF-06)
 */
public record ShiftCloseRequest(@PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal countedCash,
		@Size(max = 255) @Pattern(regexp = RequestText.PRINTABLE,
				message = RequestText.PRINTABLE_MESSAGE) String reason) {

	public ShiftCloseRequest {
		reason = RequestText.trimToNull(reason);
	}

}
