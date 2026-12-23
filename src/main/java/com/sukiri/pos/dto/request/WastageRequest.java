package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/** @param quantity the amount lost, as a positive number */
public record WastageRequest(@NotNull UUID requestKey,
		@NotNull @Positive @Digits(integer = 11, fraction = 3) BigDecimal quantity, @Size(max = 255) String reason) {

	public WastageRequest {
		reason = RequestText.trimToNull(reason);
	}

}
