package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/** @param quantityChange the amount to add, or to remove when negative */
public record AdjustmentRequest(@NotNull UUID requestKey,
		@NotNull @Digits(integer = 11, fraction = 3) BigDecimal quantityChange,
		@NotBlank @Size(max = 255) String reason) {

	public AdjustmentRequest {
		reason = RequestText.trim(reason);
	}

}
