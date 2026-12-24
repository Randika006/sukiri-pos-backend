package com.sukiri.pos.dto.request;

import com.sukiri.pos.entity.PaymentMethod;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * @param requestKey made once for each payment, so that a repeat after a lost connection is taken once
 * @param expectedTotal the total the cashier saw, in case another till changed the order
 * @param cashReceived for cash only
 * @param cardReference for a card only, and optional; never a card number (PAY-03)
 * @param sendToKitchen for takeaway: also sends what the kitchen does not have yet (PAY-10). False if left out.
 */
public record PaymentRequest(@NotNull UUID requestKey, @NotNull PaymentMethod method,
		@NotNull @Digits(integer = 10, fraction = 2) BigDecimal expectedTotal,
		@PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal cashReceived,
		@Size(max = 50) @Pattern(regexp = NOT_A_CARD_NUMBER,
				message = "Enter the reference on the card slip, never the card number.") String cardReference,
		Boolean sendToKitchen) {

	/** Refuses 12 or more digits in a row, also with spaces or hyphens between them. */
	private static final String NOT_A_CARD_NUMBER = "(?!.*(\\d[ -]?){12}).*";

	public PaymentRequest {
		cardReference = RequestText.trimToNull(cardReference);
		sendToKitchen = sendToKitchen != null && sendToKitchen;
	}

}
