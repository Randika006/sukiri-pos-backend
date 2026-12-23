package com.sukiri.pos.dto.request;

import com.sukiri.pos.entity.OrderType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * @param requestKey made once for each new order, so that a repeat after a lost connection does not add a second one
 * @param tableRef ignored for a takeaway order
 */
public record OrderCreateRequest(@NotNull UUID requestKey, @NotNull OrderType orderType,
		@Size(max = 20) @Pattern(regexp = RequestText.PRINTABLE,
				message = RequestText.PRINTABLE_MESSAGE) String tableRef,
		Long customerId, @NotEmpty @Size(max = 100) List<@NotNull @Valid Line> lines) {

	public OrderCreateRequest {
		tableRef = RequestText.trimToNull(tableRef);
	}

	public record Line(@NotNull Long itemId, @NotNull @Min(1) @Max(999) Integer quantity, @Size(max = 100) @Pattern(
			regexp = RequestText.PRINTABLE, message = RequestText.PRINTABLE_MESSAGE) String notes) {

		public Line {
			notes = RequestText.trimToNull(notes);
		}

	}

}
