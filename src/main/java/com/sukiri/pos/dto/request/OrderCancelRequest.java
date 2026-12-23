package com.sukiri.pos.dto.request;

import jakarta.validation.constraints.Size;

public record OrderCancelRequest(@Size(max = 255) String reason) {

	public OrderCancelRequest {
		reason = RequestText.trimToNull(reason);
	}

}
