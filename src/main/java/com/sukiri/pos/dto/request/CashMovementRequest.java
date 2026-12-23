package com.sukiri.pos.dto.request;

import com.sukiri.pos.entity.CashMovementType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/** @param requestKey made once for each movement, so that a repeat is counted once */
public record CashMovementRequest(@NotNull UUID requestKey, @NotNull CashMovementType type,
		@NotNull @Positive @DecimalMax(value = RequestText.MOST_CASH, message = RequestText.MOST_CASH_MESSAGE) @Digits(integer = 10,
				fraction = 2) BigDecimal amount,
		@NotBlank @Size(max = 255) @Pattern(regexp = RequestText.PRINTABLE,
				message = RequestText.PRINTABLE_MESSAGE) String reason) {

	public CashMovementRequest {
		reason = RequestText.trim(reason);
	}

}
