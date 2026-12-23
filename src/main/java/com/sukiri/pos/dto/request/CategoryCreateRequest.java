package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record CategoryCreateRequest(@NotBlank @Size(max = 100) String name, @NotNull @PositiveOrZero Integer sortOrder) {

	public CategoryCreateRequest {
		name = RequestText.trim(name);
	}

}
