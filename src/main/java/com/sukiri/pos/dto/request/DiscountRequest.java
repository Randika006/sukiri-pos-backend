package com.sukiri.pos.dto.request;

import com.sukiri.pos.entity.DiscountType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Sets a discount, or removes it when the type and value are left out.
 * @param reason needed only above the cashier limit
 * @param approval needed only when a cashier goes above their limit (DIS-07)
 */
public record DiscountRequest(DiscountType type, @Positive @Digits(integer = 10, fraction = 2) BigDecimal value,
		@Size(max = 255) String reason, @Valid ApprovalRequest approval) {

	public DiscountRequest {
		reason = RequestText.trimToNull(reason);
	}

}
