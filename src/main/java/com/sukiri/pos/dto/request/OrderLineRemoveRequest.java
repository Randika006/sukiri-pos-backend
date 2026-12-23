package com.sukiri.pos.dto.request;

import jakarta.validation.Valid;

/** @param approval needed only when a smaller order makes its fixed discount go above the cashier limit */
public record OrderLineRemoveRequest(@Valid ApprovalRequest approval) {
}
