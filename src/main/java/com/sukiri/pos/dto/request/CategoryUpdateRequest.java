package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CategoryUpdateRequest(@NotBlank @Size(max = 100) String name, @NotNull @PositiveOrZero Integer sortOrder,
		@NotNull Boolean active, @NotNull Long version) {

	public CategoryUpdateRequest {
		name = RequestText.trim(name);
	}

}
