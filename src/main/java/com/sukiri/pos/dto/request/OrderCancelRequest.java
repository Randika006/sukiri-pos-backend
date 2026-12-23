package com.sukiri.pos.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/** The reason and approval are needed only once the order was sent to the kitchen (ORD-04). */
public record OrderCancelRequest(@Size(max = 255) String reason, @Valid ApprovalRequest approval) {

	public OrderCancelRequest {
		reason = RequestText.trimToNull(reason);
	}

}
