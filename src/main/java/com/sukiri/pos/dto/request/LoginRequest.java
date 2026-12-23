package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LoginRequest(@NotBlank @Size(max = 50) String username, @NotNull @Size(min = 1, max = 200) String password) {

	public LoginRequest {
		username = RequestText.trim(username);
	}

}
