package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record ItemUpdateRequest(@NotBlank @Size(max = 100) @Pattern(regexp = RequestText.PRINTABLE,
				message = RequestText.PRINTABLE_MESSAGE) String name, @NotNull Long categoryId,
		@NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal price, @Size(max = 500) String description,
		@NotNull Boolean available, @NotNull Boolean active, @NotNull Long version) {

	public ItemUpdateRequest {
		name = RequestText.trim(name);
		description = RequestText.trimToNull(description);
	}

}
