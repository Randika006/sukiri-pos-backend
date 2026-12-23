package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.request.ApprovalRequest;
import com.sukiri.pos.entity.Approval;
import com.sukiri.pos.entity.ApprovalAction;
import com.sukiri.pos.entity.Order;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.repo.ApprovalRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.security.PasswordChecker;
import com.sukiri.pos.service.ApprovalService;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
class ApprovalServiceImpl implements ApprovalService {

	private final ApprovalRepository approvals;

	private final UserRepository users;

	private final PasswordChecker passwords;

	private final Clock clock;

	ApprovalServiceImpl(ApprovalRepository approvals, UserRepository users, PasswordChecker passwords, Clock clock) {
		this.approvals = approvals;
		this.users = users;
		this.passwords = passwords;
		this.clock = clock;
	}

	@Override
	public Approver check(ApprovalRequest approval, String device) {
		CurrentUser current = CurrentUser.get();
		if (current.isAdmin()) {
			return new Approver(current.id());
		}
		if (approval == null) {
			throw new ApiException(ErrorCode.APPROVAL_REQUIRED, "An admin must approve this.");
		}
		// An admin with a temporary password must replace it first, because someone else also knows it.
		return passwords.check(approval.username(), approval.password(), device)
			.filter(user -> user.getRole() == Role.ADMIN && !user.isMustChangePassword())
			.map(user -> new Approver(user.getId()))
			.orElseThrow(() -> new ApiException(ErrorCode.APPROVAL_REJECTED,
					"Not approved. Check the admin's username and password."));
	}

	@Override
	@Transactional(propagation = Propagation.MANDATORY)
	public Approval record(ApprovalAction action, Order order, Approver approver, String reason) {
		return approvals.save(new Approval(action, order, users.getReferenceById(CurrentUser.get().id()),
				users.getReferenceById(approver.userId()), reason, clock.instant()));
	}

}
