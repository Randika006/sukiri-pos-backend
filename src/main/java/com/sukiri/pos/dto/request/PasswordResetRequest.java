package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param password temporary; the user replaces it at the next login */
public record PasswordResetRequest(@NotBlank @Size(min = 8, max = 72) String password) {
}
