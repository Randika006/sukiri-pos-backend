package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** An admin's own details, sent inside the request that they approve. Left out when an admin is logged in. */
public record ApprovalRequest(@NotBlank @Size(max = 50) String username,
		@NotNull @Size(min = 1, max = 200) String password) {

	public ApprovalRequest {
		username = RequestText.trim(username);
	}

}
