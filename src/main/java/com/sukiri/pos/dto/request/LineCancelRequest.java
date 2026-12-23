package com.sukiri.pos.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** @param approval left out when an admin is logged in */
public record LineCancelRequest(@NotBlank @Size(max = 255) String reason, @Valid ApprovalRequest approval) {

	public LineCancelRequest {
		reason = RequestText.trim(reason);
	}

}
