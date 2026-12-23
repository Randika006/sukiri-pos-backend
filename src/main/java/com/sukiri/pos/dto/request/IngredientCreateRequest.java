package com.sukiri.pos.dto.request;

import com.sukiri.pos.entity.Unit;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Stock and cost start at zero. Opening stock is recorded as a delivery, so that its cost is known. */
public record IngredientCreateRequest(@NotBlank @Size(max = 100) String name, @NotNull Unit unit,
		@NotNull @PositiveOrZero @Digits(integer = 11, fraction = 3) BigDecimal lowStockLevel) {

	public IngredientCreateRequest {
		name = RequestText.trim(name);
	}

}
