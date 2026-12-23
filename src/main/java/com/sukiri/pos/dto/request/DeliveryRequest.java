package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * @param costBeforeVat cost of the whole delivery, not of one unit
 * @param vatReclaimable true when left out
 */
public record DeliveryRequest(@NotNull UUID requestKey,
		@NotNull @Positive @Digits(integer = 11, fraction = 3) BigDecimal quantity,
		@NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal costBeforeVat,
		@NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal vatPaid, Boolean vatReclaimable) {

	public DeliveryRequest {
		vatReclaimable = vatReclaimable == null || vatReclaimable;
	}

}
