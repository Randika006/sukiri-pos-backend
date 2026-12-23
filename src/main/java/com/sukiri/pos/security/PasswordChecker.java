package com.sukiri.pos.security;

import com.sukiri.pos.entity.User;
import com.sukiri.pos.exceptions.InvalidFieldException;
import com.sukiri.pos.repo.UserRepository;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** The only place that checks or hashes passwords. Slow on purpose, so never call it while holding a lock. */
@Component
public class PasswordChecker {

	/** BCrypt ignores anything longer. */
	private static final int MAX_BYTES = 72;

	private final UserRepository users;

	private final PasswordEncoder encoder;

	private final AttemptLimiter limiter;

	private final String unusedHash;

	PasswordChecker(UserRepository users, PasswordEncoder encoder, AttemptLimiter limiter) {
		this.users = users;
		this.encoder = encoder;
		this.limiter = limiter;
		this.unusedHash = encoder.encode("unused");
	}

	/** @return the active user with this username and password, if any */
	public Optional<User> check(String username, String password, String device) {
		limiter.begin(username, device);
		// The database also finds look-alikes, such as "ádmin" for "admin". Each would have attempts of its own.
		Optional<User> user = users.findByUsername(username)
			.filter(found -> AttemptLimiter.normalise(found.getUsername()).equals(AttemptLimiter.normalise(username)));
		// An unknown username takes as long as a wrong password, so the time does not reveal which it was.
		boolean matches = encoder.matches(password, user.map(User::getPasswordHash).orElse(unusedHash));
		if (user.isEmpty() || !matches || !user.get().isActive()) {
			return Optional.empty();
		}
		limiter.succeeded(username, device);
		return user;
	}

	/** @param field name of the request field, for the error message */
	public String hash(String password, String field) {
		if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
			throw new InvalidFieldException(field, "This password is too long.");
		}
		return encoder.encode(password);
	}

}
