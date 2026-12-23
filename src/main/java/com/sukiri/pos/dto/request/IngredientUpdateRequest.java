package com.sukiri.pos.dto.request;

import com.sukiri.pos.entity.Unit;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record IngredientUpdateRequest(@NotBlank @Size(max = 100) String name, @NotNull Unit unit,
		@NotNull @PositiveOrZero @Digits(integer = 11, fraction = 3) BigDecimal lowStockLevel, @NotNull Boolean active,
		@NotNull Long version) {

	public IngredientUpdateRequest {
		name = RequestText.trim(name);
	}

}
