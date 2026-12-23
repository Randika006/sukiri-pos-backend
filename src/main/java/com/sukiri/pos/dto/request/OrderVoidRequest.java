package com.sukiri.pos.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * @param requestKey made once for each void, so that a repeat after a lost connection refunds once
 * @param approval left out when an admin is logged in (VOID-06)
 */
public record OrderVoidRequest(@NotNull UUID requestKey, @NotBlank @Size(max = 255) String reason,
		@Valid ApprovalRequest approval) {

	public OrderVoidRequest {
		reason = RequestText.trim(reason);
	}

}
