package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(@NotNull @Size(min = 1, max = 200) String currentPassword,
		@NotBlank @Size(min = 8, max = 72) String newPassword) {
}
