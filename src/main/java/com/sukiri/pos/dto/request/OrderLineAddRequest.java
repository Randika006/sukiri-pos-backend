package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** @param requestKey made once for each new line, so that a repeat does not add a second one */
public record OrderLineAddRequest(@NotNull UUID requestKey, @NotNull Long itemId,
		@NotNull @Min(1) @Max(999) Integer quantity, @Size(max = 100) @Pattern(regexp = RequestText.PRINTABLE,
				message = RequestText.PRINTABLE_MESSAGE) String notes) {

	public OrderLineAddRequest {
		notes = RequestText.trimToNull(notes);
	}

}
