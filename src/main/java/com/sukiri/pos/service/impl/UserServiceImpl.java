package com.sukiri.pos.service.impl;

import com.sukiri.pos.dto.mapper.UserMapper;
import com.sukiri.pos.dto.request.PasswordResetRequest;
import com.sukiri.pos.dto.request.UserCreateRequest;
import com.sukiri.pos.dto.request.UserUpdateRequest;
import com.sukiri.pos.dto.response.UserResponse;
import com.sukiri.pos.entity.AuditAction;
import com.sukiri.pos.entity.Role;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.exceptions.StaleDataException;
import com.sukiri.pos.repo.RefreshTokenRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.PasswordChecker;
import com.sukiri.pos.service.AuditService;
import com.sukiri.pos.service.UserService;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class UserServiceImpl implements UserService {

	private final UserRepository users;

	private final RefreshTokenRepository logins;

	private final PasswordChecker passwords;

	private final AuditService audit;

	private final Clock clock;

	UserServiceImpl(UserRepository users, RefreshTokenRepository logins, PasswordChecker passwords, AuditService audit,
			Clock clock) {
		this.users = users;
		this.logins = logins;
		this.passwords = passwords;
		this.audit = audit;
		this.clock = clock;
	}

	@Override
	@Transactional(readOnly = true)
	public List<UserResponse> list() {
		return users.findAllInOrder().stream().map(UserMapper::toResponse).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public UserResponse get(Long id) {
		return UserMapper.toResponse(users.findById(id).orElseThrow(() -> new NotFoundException("User")));
	}

	@Override
	public UserResponse create(UserCreateRequest request) {
		if (users.existsByUsername(request.username())) {
			throw new ApiException(ErrorCode.DUPLICATE_NAME,
					"There is already a user called " + request.username() + ".");
		}
		User user = new User(request.username());
		user.setFullName(request.fullName());
		user.setRole(request.role());
		user.setPassword(passwords.hash(request.password(), "password"), true);
		UserResponse created = UserMapper.toResponse(users.saveAndFlush(user));
		audit.record(AuditAction.USER_CREATED, created.id(), null, created);
		return created;
	}

	@Override
	public UserResponse update(Long id, UserUpdateRequest request) {
		// Admins are locked first and always in the same order, so the count below stays true until this commits.
		List<User> activeAdmins = users.findActiveAdminsForUpdate();
		User user = lock(id);
		StaleDataException.check(user, request.version());
		boolean staysAdmin = request.active() && request.role() == Role.ADMIN;
		if (!staysAdmin && activeAdmins.equals(List.of(user))) {
			throw new ApiException(ErrorCode.LAST_ADMIN,
					"This is the only active admin. Make someone else an admin first.");
		}
		UserResponse before = UserMapper.toResponse(user);
		user.setFullName(request.fullName());
		user.setRole(request.role());
		user.setActive(request.active());
		UserResponse after = UserMapper.toResponse(users.saveAndFlush(user));
		if (!request.active()) {
			logins.revokeAllOfUser(id, clock.instant());
		}
		audit.record(AuditAction.USER_UPDATED, id, before, after);
		return after;
	}

	@Override
	public UserResponse resetPassword(Long id, PasswordResetRequest request) {
		String hash = passwords.hash(request.password(), "password");
		User user = lock(id);
		user.setPassword(hash, true);
		UserResponse after = UserMapper.toResponse(users.saveAndFlush(user));
		logins.revokeAllOfUser(id, clock.instant());
		audit.record(AuditAction.PASSWORD_RESET, id, null, null);
		return after;
	}

	private User lock(Long id) {
		return users.findByIdForUpdate(id).orElseThrow(() -> new NotFoundException("User"));
	}

}
