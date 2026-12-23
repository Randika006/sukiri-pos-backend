package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

public record ShiftOpenRequest(
		@NotNull @PositiveOrZero @DecimalMax(value = RequestText.MOST_CASH, message = RequestText.MOST_CASH_MESSAGE) @Digits(integer = 10,
				fraction = 2) BigDecimal openingFloat) {
}
