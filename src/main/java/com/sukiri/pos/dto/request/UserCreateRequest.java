package com.sukiri.pos.dto.request;

import com.sukiri.pos.entity.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** @param password temporary; the user replaces it at the first login */
public record UserCreateRequest(
		@NotNull @Size(min = 3, max = 50) @Pattern(regexp = "[A-Za-z0-9._-]*",
				message = "Use only letters, numbers, dots, dashes and underscores.") String username,
		@NotBlank @Size(max = 100) @Pattern(regexp = RequestText.PRINTABLE,
				message = RequestText.PRINTABLE_MESSAGE) String fullName, @NotNull Role role,
		@NotBlank @Size(min = 8, max = 72) String password) {

	public UserCreateRequest {
		username = RequestText.trim(username);
		fullName = RequestText.trim(fullName);
	}

}
