package com.sukiri.pos.service.impl;

import com.sukiri.pos.config.AppProperties;
import com.sukiri.pos.dto.mapper.UserMapper;
import com.sukiri.pos.dto.request.ChangePasswordRequest;
import com.sukiri.pos.dto.request.LoginRequest;
import com.sukiri.pos.dto.response.SessionResponse;
import com.sukiri.pos.dto.response.UserResponse;
import com.sukiri.pos.entity.AuditAction;
import com.sukiri.pos.entity.RefreshToken;
import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.ApiException;
import com.sukiri.pos.exceptions.ErrorCode;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.exceptions.NotFoundException;
import com.sukiri.pos.repo.RefreshTokenRepository;
import com.sukiri.pos.repo.UserRepository;
import com.sukiri.pos.security.CurrentUser;
import com.sukiri.pos.security.PasswordChecker;
import com.sukiri.pos.security.TokenIssuer;
import com.sukiri.pos.service.AuditService;
import com.sukiri.pos.service.AuthService;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
class AuthServiceImpl implements AuthService {

	private final UserRepository users;

	private final RefreshTokenRepository logins;

	private final PasswordChecker passwords;

	private final TokenIssuer tokens;

	private final AuditService audit;

	private final AppProperties properties;

	private final Clock clock;

	AuthServiceImpl(UserRepository users, RefreshTokenRepository logins, PasswordChecker passwords, TokenIssuer tokens,
			AuditService audit, AppProperties properties, Clock clock) {
		this.users = users;
		this.logins = logins;
		this.passwords = passwords;
		this.tokens = tokens;
		this.audit = audit;
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	public NewSession login(LoginRequest request, String device) {
		User user = passwords.check(request.username(), request.password(), device)
			.orElseThrow(() -> new ApiException(ErrorCode.BAD_CREDENTIALS, "The username or password is wrong."));
		logins.deleteExpired(clock.instant());
		return start(user);
	}

	@Override
	@Transactional(readOnly = true)
	public SessionResponse refresh(String refreshToken) {
		if (refreshToken == null) {
			throw notLoggedIn();
		}
		return logins.findValidByHash(TokenIssuer.hash(refreshToken), clock.instant())
			.map(this::toResponse)
			.orElseThrow(AuthServiceImpl::notLoggedIn);
	}

	@Override
	public void logout(String refreshToken) {
		if (refreshToken != null) {
			logins.revokeByHash(TokenIssuer.hash(refreshToken), clock.instant());
		}
	}

	@Override
	@Transactional(readOnly = true)
	public UserResponse me() {
		return UserMapper.toResponse(currentUser());
	}

	@Override
	public NewSession changePassword(ChangePasswordRequest request, String device) {
		User user = passwords.check(CurrentUser.get().username(), request.currentPassword(), device)
			.orElseThrow(() -> new InvalidFieldException("currentPassword", "This is not your current password."));
		if (request.newPassword().equals(request.currentPassword())) {
			throw new InvalidFieldException("newPassword", "Choose a password that is different from the current one.");
		}
		user.setPassword(passwords.hash(request.newPassword(), "newPassword"), false);
		users.saveAndFlush(user);
		logins.revokeAllOfUser(user.getId(), clock.instant());
		audit.record(AuditAction.PASSWORD_CHANGED, user.getId(), null, null);
		return start(user);
	}

	private NewSession start(User user) {
		Instant now = clock.instant();
		String refreshToken = tokens.newRefreshToken();
		RefreshToken login = logins.saveAndFlush(new RefreshToken(user, TokenIssuer.hash(refreshToken), now,
				now.plus(properties.security().refreshTokenLifetime())));
		return new NewSession(toResponse(login), refreshToken);
	}

	private SessionResponse toResponse(RefreshToken login) {
		return new SessionResponse(tokens.accessToken(login), UserMapper.toResponse(login.getUser()));
	}

	private User currentUser() {
		return users.findById(CurrentUser.get().id()).orElseThrow(() -> new NotFoundException("User"));
	}

	private static ApiException notLoggedIn() {
		return new ApiException(ErrorCode.NOT_AUTHENTICATED, "Log in to continue.");
	}

}
