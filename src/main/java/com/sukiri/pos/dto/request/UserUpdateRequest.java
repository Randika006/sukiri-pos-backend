package com.sukiri.pos.dto.request;

import com.sukiri.pos.entity.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** The username cannot change, so that past records stay clear. */
public record UserUpdateRequest(@NotBlank @Size(max = 100) @Pattern(regexp = RequestText.PRINTABLE,
				message = RequestText.PRINTABLE_MESSAGE) String fullName,
		@NotNull Role role, @NotNull Boolean active, @NotNull Long version) {

	public UserUpdateRequest {
		fullName = RequestText.trim(fullName);
	}

}
