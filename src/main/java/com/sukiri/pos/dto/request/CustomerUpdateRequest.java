package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CustomerUpdateRequest(
		@NotBlank @Size(max = 100) @Pattern(regexp = RequestText.NAME, message = RequestText.NAME_MESSAGE) String name,
		@NotBlank @Pattern(regexp = PhoneNumber.VALID, message = PhoneNumber.MESSAGE) String phone,
		@Email @Size(max = 254) String email,
		@Size(max = 255) @Pattern(regexp = RequestText.LINES, message = RequestText.LINES_MESSAGE) String address,
		@Pattern(regexp = RequestText.TIN, message = RequestText.TIN_MESSAGE) String tin,
		@Size(max = 500) @Pattern(regexp = RequestText.LINES, message = RequestText.LINES_MESSAGE) String notes,
		@NotNull Boolean active, @NotNull Long version) {

	public CustomerUpdateRequest {
		name = RequestText.trim(name);
		phone = PhoneNumber.normalise(phone);
		email = RequestText.trimToNull(email);
		address = RequestText.lines(address);
		tin = RequestText.trimToNull(tin);
		notes = RequestText.lines(notes);
	}

}
