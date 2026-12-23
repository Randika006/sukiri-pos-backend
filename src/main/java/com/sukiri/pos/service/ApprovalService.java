package com.sukiri.pos.service;

import com.sukiri.pos.dto.request.ApprovalRequest;
import com.sukiri.pos.entity.Approval;
import com.sukiri.pos.entity.ApprovalAction;
import com.sukiri.pos.entity.Order;

/** Admin approval of one action (AUTH-03, AUTH-04). It gives out no token, so it cannot be used again. */
public interface ApprovalService {

	/** Proof that {@link #check} accepted an admin */
	record Approver(Long userId) {
	}

	/**
	 * Checks who approves. Call this before locking anything, because checking a password is slow.
	 * @param approval null when none was sent; a logged-in admin does not need one
	 */
	Approver check(ApprovalRequest approval, String device);

	/** Saves the approval in the same transaction as the action it allows. */
	Approval record(ApprovalAction action, Order order, Approver approver, String reason);

}
